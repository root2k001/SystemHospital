package service;

import configuraciones.PeruTime;
import dao.ConsultaDao;
import dao.DoctorDao;
import dao.PacienteDao;
import models.Consulta;
import models.Doctor;
import models.Paciente;
import models.Usuario;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Appointment booking rules: Lima clock, doctor schedule, occupancy, and pricing.
 */
public class CitaService {

    public static final BigDecimal IGV_RATE = new BigDecimal("0.18");
    private static final Set<String> TIPOS_RESERVA = Set.of("titular", "familiar");
    private static final Set<String> METODOS_PAGO = Set.of("inmediato", "presencial");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] CODIGO_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int MOTIVO_MAX = 250;

    static final String DNI_OCUPADO_RESERVA =
            "No se puede completar la reserva: el DNI de esta cuenta ya está asociado a otro registro de paciente. Contacta a la clínica.";

    private final ConsultaDao consultaDao;
    private final DoctorDao doctorDao;
    private final PacienteDao pacienteDao;
    private final Clock clock;

    public CitaService() {
        this(new ConsultaDao(), new DoctorDao(), new PacienteDao(), Clock.system(PeruTime.ZONE));
    }

    public CitaService(ConsultaDao consultaDao, DoctorDao doctorDao, Clock clock) {
        this(consultaDao, doctorDao, new PacienteDao(), clock);
    }

    public CitaService(ConsultaDao consultaDao, DoctorDao doctorDao, PacienteDao pacienteDao, Clock clock) {
        this.consultaDao = consultaDao;
        this.doctorDao = doctorDao;
        this.pacienteDao = pacienteDao;
        this.clock = clock;
    }

    public List<Map<String, Object>> listarPorUsuario(int usuarioId) throws SQLException {
        return consultaDao.listarPorUsuario(usuarioId);
    }

    public List<String> listarHorasOcupadas(int doctorId, String fecha)
            throws SQLException, BusinessException {
        if (doctorId <= 0) {
            throw new BusinessException(400, "Parámetro 'doctorId' requerido.");
        }
        LocalDate parsed = PeruTime.parseFecha(fecha);
        if (parsed == null) {
            throw new BusinessException(400, "La fecha debe tener el formato AAAA-MM-DD.");
        }
        if (doctorDao.obtenerActivoPorId(doctorId) == null) {
            throw new BusinessException(404, "El médico no está disponible.");
        }
        return doctorDao.listarHorasOcupadas(doctorId, parsed.toString());
    }

    public boolean cancelar(String codigo, int usuarioId) throws SQLException, BusinessException {
        if (codigo == null || codigo.isBlank()) {
            throw new BusinessException(400, "El código de reserva es obligatorio.");
        }
        return consultaDao.cancelarCita(codigo.trim(), usuarioId);
    }

    public Map<String, Object> reservar(Usuario usuario, ReservaRequest request)
            throws SQLException, BusinessException {

        String tipoReserva = normalize(request.tipoReserva);
        String metodoPago = normalize(request.metodoPago);
        String fechaRaw = request.fecha == null ? "" : request.fecha.trim();
        String horaRaw = request.hora == null ? "" : request.hora.trim();
        String motivo = request.motivo == null ? "" : request.motivo.trim();

        if (!TIPOS_RESERVA.contains(tipoReserva)) {
            throw new BusinessException(400, "El tipo de reserva no es válido.");
        }
        if (!METODOS_PAGO.contains(metodoPago)) {
            throw new BusinessException(400, "El método de pago no es válido.");
        }
        if (request.doctorId <= 0 || fechaRaw.isEmpty() || horaRaw.isEmpty()) {
            throw new BusinessException(400, "Faltan datos obligatorios: doctorId, fecha, hora.");
        }
        if (motivo.isEmpty()) {
            throw new BusinessException(400, "El motivo de consulta es obligatorio.");
        }
        if (motivo.length() > MOTIVO_MAX) {
            throw new BusinessException(400, "El motivo de consulta es demasiado largo.");
        }

        LocalDate fecha = PeruTime.parseFecha(fechaRaw);
        LocalTime hora = PeruTime.parseHora(horaRaw);
        if (fecha == null || hora == null) {
            throw new BusinessException(400, "La fecha u hora de la cita no es válida.");
        }

        ZonedDateTime citaEnLima = PeruTime.at(fecha, hora);
        if (!citaEnLima.isAfter(PeruTime.now(clock))) {
            throw new BusinessException(400, "Solo se pueden reservar citas en una fecha y hora futuras.");
        }

        Doctor doctor = doctorDao.obtenerActivoPorId(request.doctorId);
        if (doctor == null) {
            throw new BusinessException(400, "El médico seleccionado no existe o no está activo.");
        }

        String diaSemana = PeruTime.diaSemana(fecha);
        if (!doctorDao.horarioActivoExiste(doctor.getId(), diaSemana, horaRaw)) {
            throw new BusinessException(400, "El horario seleccionado no pertenece a la agenda activa del médico.");
        }

        int pacienteId = resolverPaciente(usuario, tipoReserva, request.pacienteId);

        Map<String, Object> citaExistente = consultaDao.buscarCitaActivaPaciente(
                pacienteId, fecha.toString(), horaRaw);
        if (citaExistente != null && citaExistente.get("hora") != null) {
            String horaExistente = String.valueOf(citaExistente.get("hora"));
            String doctorExistente = String.valueOf(citaExistente.get("doctorNombre"));
            throw new BusinessException(409,
                    "Este paciente ya tiene una cita programada a las " + horaExistente
                            + " con el Dr. " + doctorExistente + ".");
        }

        if (doctorDao.estaOcupado(doctor.getId(), fecha.toString(), horaRaw)) {
            throw new BusinessException(409, "El horario seleccionado ya no está disponible. Por favor elige otro.");
        }

        BigDecimal subtotal = doctorDao.obtenerPrecioActivo(doctor.getId());
        if (subtotal == null) {
            throw new BusinessException(400, "No se pudo obtener el precio del médico.");
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal igv = subtotal.multiply(IGV_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(igv);

        Consulta consulta = new Consulta(
                pacienteId,
                doctor.getId(),
                fecha.toString(),
                horaRaw,
                motivo,
                generarCodigo(),
                metodoPago,
                "Reservada",
                tipoReserva);

        int citaId = insertarConCodigoUnico(consulta);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("estado", true);
        result.put("mensaje", "Cita registrada exitosamente.");
        result.put("codigoReserva", consulta.getCodigoReserva());
        result.put("citaId", citaId);
        result.put("subtotal", subtotal);
        result.put("igv", igv);
        result.put("total", total);
        result.put("metodoPago", metodoPago);
        result.put("estadoPago", ConsultaDao.estadoPagoDe(metodoPago));
        result.put("simulacionPago", "inmediato".equals(metodoPago));
        return result;
    }

    private int resolverPaciente(Usuario usuario, String tipoReserva, int pacienteId)
            throws SQLException, BusinessException {
        if ("titular".equals(tipoReserva)) {
            rechazarSiDniOcupadoPorOtroRegistro(usuario);
            int titularId;
            try {
                titularId = consultaDao.obtenerOCrearPacienteTitular(usuario);
            } catch (SQLException e) {
                if (esViolacionUnicidad(e)) {
                    throw new BusinessException(409, DNI_OCUPADO_RESERVA);
                }
                throw e;
            }
            if (titularId < 0) {
                throw new BusinessException(500, "No se pudo identificar el paciente titular.");
            }
            return titularId;
        }
        if (pacienteId <= 0) {
            throw new BusinessException(400, "Se debe seleccionar un familiar/conocido registrado.");
        }
        if (!consultaDao.pacientePerteneceAUsuario(pacienteId, usuario.getId())) {
            throw new BusinessException(403, "El paciente seleccionado no pertenece a tu cuenta.");
        }
        return pacienteId;
    }

    private int insertarConCodigoUnico(Consulta consulta) throws SQLException, BusinessException {
        SQLException lastUnique = null;
        for (int intento = 0; intento < 5; intento++) {
            try {
                int id = consultaDao.registrarCita(consulta);
                if (id <= 0) {
                    throw new SQLException("No se pudo registrar la cita.");
                }
                return id;
            } catch (SQLException e) {
                if (esViolacionUnicidad(e) && esCodigoDuplicado(e)) {
                    lastUnique = e;
                    consulta.setCodigoReserva(generarCodigo());
                    continue;
                }
                if (esViolacionUnicidad(e) && esPacienteDuplicado(e)) {
                    throw new BusinessException(409,
                            "Este paciente ya tiene una cita programada a las " + consulta.getHora()
                                    + " con otro médico.");
                }
                if (esViolacionUnicidad(e)) {
                    throw new BusinessException(409,
                            "El horario seleccionado ya no está disponible. Por favor elige otro.");
                }
                throw e;
            }
        }
        throw lastUnique != null ? lastUnique : new SQLException("No se pudo generar un código de reserva único.");
    }

    private void rechazarSiDniOcupadoPorOtroRegistro(Usuario usuario) throws SQLException, BusinessException {
        String dni = usuario.getDni() == null ? "" : usuario.getDni().trim();
        if (dni.isEmpty()) {
            return;
        }
        Paciente existente = pacienteDao.buscarPorDni(dni);
        if (existente != null && existente.getUsuarioId() != usuario.getId()) {
            throw new BusinessException(409, DNI_OCUPADO_RESERVA);
        }
    }

    private boolean esViolacionUnicidad(SQLException e) {
        int code = e.getErrorCode();
        return code == 2601 || code == 2627;
    }

    private boolean esCodigoDuplicado(SQLException e) {
        String message = e.getMessage();
        return message != null && message.contains("UQ_Consultas_codigo_reserva");
    }

    private boolean esPacienteDuplicado(SQLException e) {
        String message = e.getMessage();
        return message != null && message.contains("UX_Consultas_PacienteFechaHora_Activas");
    }

    private String generarCodigo() {
        StringBuilder sb = new StringBuilder("HP-");
        for (int i = 0; i < 8; i++) {
            sb.append(CODIGO_CHARS[RANDOM.nextInt(CODIGO_CHARS.length)]);
        }
        return sb.toString();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    public static final class ReservaRequest {
        public String tipoReserva;
        public int doctorId;
        public String fecha;
        public String hora;
        public String motivo;
        public String metodoPago;
        public int pacienteId;
    }
}
