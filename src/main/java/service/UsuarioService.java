package service;

import dao.UsuariosDao;

import java.math.BigDecimal;
import java.sql.SQLException;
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

    private final UsuariosDao usuariosDao;

    public UsuarioService() {
        this(new UsuariosDao());
    }

    public UsuarioService(UsuariosDao usuariosDao) {
        this.usuariosDao = usuariosDao;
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
