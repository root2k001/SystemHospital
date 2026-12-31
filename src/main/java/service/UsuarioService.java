package service;

import configuraciones.PeruTime;
import dao.UsuariosDao;
import models.Usuario;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Profile updates with numeric bounds and profile-photo validation.
 */
public class UsuarioService {

    private static final Set<String> TIPOS_SANGRE = Set.of(
            "A+", "A-", "O+", "O-", "B+", "B-", "AB+", "AB-");
    private static final Pattern CORREO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern DATA_URL = Pattern.compile(
            "^data:(image/(?:jpeg|jpg|png|webp|gif));base64,([A-Za-z0-9+/=\\r\\n]+)$",
            Pattern.CASE_INSENSITIVE);
    private static final int FOTO_MAX_BYTES = 400_000;
    private static final BigDecimal PESO_MIN = new BigDecimal("2");
    private static final BigDecimal PESO_MAX = new BigDecimal("400");
    private static final BigDecimal ALTURA_MIN = new BigDecimal("0.40");
    private static final BigDecimal ALTURA_MAX = new BigDecimal("2.50");

    private static final int NOMBRE_MAX = 100;
    private static final int APELLIDO_MAX = 100;
    private static final int CONTRASENA_MIN = 8;
    private static final int CONTRASENA_MAX = 72;
    private static final int GENERO_MAX = 20;

    private final UsuariosDao usuariosDao;
    private final Clock clock;

    public UsuarioService() {
        this(new UsuariosDao(), Clock.system(PeruTime.ZONE));
    }

    public UsuarioService(UsuariosDao usuariosDao) {
        this(usuariosDao, Clock.system(PeruTime.ZONE));
    }

    public UsuarioService(UsuariosDao usuariosDao, Clock clock) {
        this.usuariosDao = usuariosDao;
        this.clock = clock;
    }

    public Usuario registrar(Usuario usuario) throws SQLException, BusinessException {
        if (usuario == null) {
            throw new BusinessException(400, "Faltan datos obligatorios del usuario.");
        }

        String nombre = Validaciones.requerido(usuario.getNombre(), "El nombre es obligatorio.");
        String apellido = Validaciones.requerido(usuario.getApellido(), "El apellido es obligatorio.");
        String dni = Validaciones.dni(usuario.getDni());
        String correo = Validaciones.correoObligatorio(usuario.getCorreo());
        String contrasena = Validaciones.requerido(usuario.getContrasena(), "La contraseña es obligatoria.");
        String fecha = Validaciones.fechaNacimientoOpcional(usuario.getFechNac(), clock);
        String genero = usuario.getSexo() == null ? "" : usuario.getSexo().trim();

        Validaciones.maxLength(nombre, NOMBRE_MAX, "El nombre es demasiado largo.");
        Validaciones.maxLength(apellido, APELLIDO_MAX, "El apellido es demasiado largo.");
        Validaciones.maxLength(genero, GENERO_MAX, "El género es demasiado largo.");
        if (contrasena.length() < CONTRASENA_MIN) {
            throw new BusinessException(400, "La contraseña debe tener al menos 8 caracteres.");
        }
        if (contrasena.length() > CONTRASENA_MAX) {
            throw new BusinessException(400, "La contraseña es demasiado larga.");
        }

        usuario.setNombre(nombre);
        usuario.setApellido(apellido);
        usuario.setDni(dni);
        usuario.setCorreo(correo);
        usuario.setContrasena(contrasena);
        usuario.setFechNac(fecha.isEmpty() ? null : fecha);
        usuario.setSexo(genero.isEmpty() ? null : genero);
        usuario.setRol("titular");
        usuario.setDoctorId(null);

        if (usuariosDao.existeCorreo(correo)) {
            throw new BusinessException(409, "Ya existe un usuario registrado con ese correo.");
        }
        if (usuariosDao.existeDni(dni)) {
            throw new BusinessException(409, "Ya existe un usuario registrado con ese DNI.");
        }

        try {
            Usuario creado = usuariosDao.registrarUsuario(usuario);
            if (creado == null) {
                throw new BusinessException(409, "El usuario ya existe.");
            }
            return creado;
        } catch (SQLException e) {
            if (esViolacionUnicidad(e)) {
                String message = e.getMessage() == null ? "" : e.getMessage();
                if (message.contains("UQ_Usuarios_correo") || message.toLowerCase(Locale.ROOT).contains("correo")) {
                    throw new BusinessException(409, "Ya existe un usuario registrado con ese correo.");
                }
                throw new BusinessException(409, "Ya existe un usuario registrado con ese DNI.");
            }
            throw e;
        }
    }

    private boolean esViolacionUnicidad(SQLException e) {
        int code = e.getErrorCode();
        return code == 2601 || code == 2627;
    }

    public void actualizarDatos(int usuarioId, String correo, String altura, String peso, String tipoSangre)
            throws SQLException, BusinessException {

        String correoNorm = correo == null ? "" : correo.trim();
        if (correoNorm.isEmpty() || !CORREO.matcher(correoNorm).matches()) {
            throw new BusinessException(400, "El correo no es válido.");
        }

        String pesoNorm = normalizeDecimal(peso, "peso", PESO_MIN, PESO_MAX);
        String alturaNorm = normalizeDecimal(altura, "altura", ALTURA_MIN, ALTURA_MAX);

        String sangreNorm = tipoSangre == null ? "" : tipoSangre.trim().toUpperCase(Locale.ROOT);
        if (!sangreNorm.isEmpty() && !TIPOS_SANGRE.contains(sangreNorm)) {
            throw new BusinessException(400, "El tipo de sangre no es válido.");
        }

        if (usuariosDao.existeOtroUsuarioConCorreo(usuarioId, correoNorm)) {
            throw new BusinessException(409, "Ya existe otro usuario utilizando ese correo.");
        }

        boolean actualizado = usuariosDao.actualizarPerfil(
                usuarioId,
                alturaNorm,
                pesoNorm,
                sangreNorm.isEmpty() ? null : sangreNorm,
                correoNorm);
        if (!actualizado) {
            throw new BusinessException(500, "No se actualizaron los datos.");
        }
    }

    public DatosClinicos actualizarDatosClinicos(int usuarioId, String peso, String altura, String tipoSangre)
            throws SQLException, BusinessException {
        DatosClinicos normalizados = normalizarDatosClinicos(peso, altura, tipoSangre);
        boolean actualizado = usuariosDao.actualizarDatosClinicos(
                usuarioId,
                normalizados.altura(),
                normalizados.peso(),
                normalizados.tipoSangre().isEmpty() ? null : normalizados.tipoSangre());
        if (!actualizado) {
            throw new BusinessException(500, "No se actualizaron los datos clínicos.");
        }
        return normalizados;
    }

    /**
     * Optional booking update: a blank field means "leave the stored value unchanged".
     */
    public DatosClinicos actualizarDatosClinicosOpcionales(int usuarioId, String peso, String altura, String tipoSangre)
            throws SQLException, BusinessException {
        boolean actualizarPeso = peso != null && !peso.isBlank();
        boolean actualizarAltura = altura != null && !altura.isBlank();
        boolean actualizarSangre = tipoSangre != null && !tipoSangre.isBlank();

        String pesoNorm = actualizarPeso ? normalizeDecimal(peso, "peso", PESO_MIN, PESO_MAX) : null;
        String alturaNorm = actualizarAltura ? normalizeDecimal(altura, "altura", ALTURA_MIN, ALTURA_MAX) : null;
        String sangreNorm = null;
        if (actualizarSangre) {
            sangreNorm = tipoSangre.trim().toUpperCase(Locale.ROOT);
            if (!TIPOS_SANGRE.contains(sangreNorm)) {
                throw new BusinessException(400, "El tipo de sangre no es válido.");
            }
        }

        if (actualizarPeso || actualizarAltura || actualizarSangre) {
            boolean actualizado = usuariosDao.actualizarDatosClinicosParcial(
                    usuarioId,
                    actualizarPeso, pesoNorm,
                    actualizarAltura, alturaNorm,
                    actualizarSangre, sangreNorm);
            if (!actualizado) {
                throw new BusinessException(500, "No se actualizaron los datos clínicos.");
            }
        }
        return datosClinicosAlmacenados(usuarioId);
    }

    public Usuario actualizarPerfilParcial(int usuarioId, String correo,
                                          boolean actualizarPeso, String peso,
                                          boolean actualizarAltura, String altura,
                                          boolean actualizarSangre, String tipoSangre)
            throws SQLException, BusinessException {
        String correoNorm = correo == null ? "" : correo.trim();
        if (correoNorm.isEmpty() || !CORREO.matcher(correoNorm).matches()) {
            throw new BusinessException(400, "El correo no es válido.");
        }
        if (usuariosDao.existeOtroUsuarioConCorreo(usuarioId, correoNorm)) {
            throw new BusinessException(409, "Ya existe otro usuario utilizando ese correo.");
        }

        String pesoNorm = actualizarPeso ? normalizeDecimal(peso, "peso", PESO_MIN, PESO_MAX) : null;
        String alturaNorm = actualizarAltura ? normalizeDecimal(altura, "altura", ALTURA_MIN, ALTURA_MAX) : null;
        String sangreNorm = null;
        if (actualizarSangre) {
            sangreNorm = tipoSangre == null ? "" : tipoSangre.trim().toUpperCase(Locale.ROOT);
            if (!sangreNorm.isEmpty() && !TIPOS_SANGRE.contains(sangreNorm)) {
                throw new BusinessException(400, "El tipo de sangre no es válido.");
            }
        }

        boolean actualizado = usuariosDao.actualizarPerfilParcial(
                usuarioId, correoNorm,
                actualizarPeso, pesoNorm,
                actualizarAltura, alturaNorm,
                actualizarSangre, sangreNorm == null || sangreNorm.isEmpty() ? null : sangreNorm);
        if (!actualizado) {
            throw new BusinessException(500, "No se actualizaron los datos.");
        }
        Usuario fresco = usuariosDao.obtenerPorId(usuarioId);
        if (fresco == null) {
            throw new BusinessException(500, "No se actualizaron los datos.");
        }
        return fresco;
    }

    public Usuario obtenerPorId(int usuarioId) throws SQLException {
        return usuariosDao.obtenerPorId(usuarioId);
    }

    private DatosClinicos datosClinicosAlmacenados(int usuarioId) throws SQLException, BusinessException {
        Usuario fresco = usuariosDao.obtenerPorId(usuarioId);
        if (fresco == null) {
            throw new BusinessException(500, "No se actualizaron los datos clínicos.");
        }
        return new DatosClinicos(
                fresco.getPeso() == null ? "" : fresco.getPeso(),
                fresco.getAltura() == null ? "" : fresco.getAltura(),
                fresco.getTipoDeSangre() == null ? "" : fresco.getTipoDeSangre());
    }

    public DatosClinicos normalizarDatosClinicos(String peso, String altura, String tipoSangre)
            throws BusinessException {
        String pesoNorm = normalizeDecimal(peso, "peso", PESO_MIN, PESO_MAX);
        String alturaNorm = normalizeDecimal(altura, "altura", ALTURA_MIN, ALTURA_MAX);
        String sangreNorm = tipoSangre == null ? "" : tipoSangre.trim().toUpperCase(Locale.ROOT);
        if (!sangreNorm.isEmpty() && !TIPOS_SANGRE.contains(sangreNorm)) {
            throw new BusinessException(400, "El tipo de sangre no es válido.");
        }
        return new DatosClinicos(pesoNorm, alturaNorm, sangreNorm);
    }

    public record DatosClinicos(String peso, String altura, String tipoSangre) {
    }

    public String actualizarFoto(int usuarioId, String foto) throws SQLException, BusinessException {
        String validada = validarFoto(foto);
        boolean ok = usuariosDao.actualizarFoto(usuarioId, validada);
        if (!ok) {
            throw new BusinessException(500, "No se pudo guardar la foto.");
        }
        return validada;
    }

    public String validarFoto(String foto) throws BusinessException {
        if (foto == null || foto.isBlank()) {
            throw new BusinessException(400, "Debes enviar una imagen de perfil.");
        }
        String trimmed = foto.trim();
        var matcher = DATA_URL.matcher(trimmed);
        if (!matcher.matches()) {
            throw new BusinessException(400, "La foto debe ser una imagen JPEG, PNG, WEBP o GIF.");
        }

        String mime = matcher.group(1).toLowerCase(Locale.ROOT);
        String payload = matcher.group(2).replaceAll("\\s", "");
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(payload);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(400, "La foto de perfil no es válida.");
        }
        if (bytes.length == 0 || bytes.length > FOTO_MAX_BYTES) {
            throw new BusinessException(400, "La foto de perfil supera el tamaño máximo permitido.");
        }
        if (!coincideMime(mime, bytes)) {
            throw new BusinessException(400, "El contenido de la foto no coincide con el tipo de imagen.");
        }

        String mimeCanonico = "image/jpg".equals(mime) ? "image/jpeg" : mime;
        return "data:" + mimeCanonico + ";base64," + payload;
    }

    private String normalizeDecimal(String raw, String campo, BigDecimal min, BigDecimal max)
            throws BusinessException {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        BigDecimal value;
        try {
            value = new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException(400, "El " + campo + " debe ser un número válido.");
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new BusinessException(400,
                    "El " + campo + " debe estar entre " + min.toPlainString() + " y " + max.toPlainString() + ".");
        }
        return value.stripTrailingZeros().toPlainString();
    }

    private boolean coincideMime(String mime, byte[] bytes) {
        if (bytes.length < 12) {
            return false;
        }
        return switch (mime) {
            case "image/jpeg", "image/jpg" -> bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF;
            case "image/png" -> bytes[0] == (byte) 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
            case "image/gif" -> bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F';
            case "image/webp" -> bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            default -> false;
        };
    }
}
