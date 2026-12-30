package service;

import dao.ConsultaDao;
import dao.DoctorDao;
import dao.PacienteDao;
import models.Consulta;
import models.Doctor;
import models.Paciente;
import models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CitaServiceTest {

    /** 2026-12-21 10:00 America/Lima (Monday). */
    private static final Clock LIMA_MORNING = Clock.fixed(
            Instant.parse("2026-12-21T15:00:00Z"), ZoneOffset.UTC);

    /**
     * 2026-12-20 20:30 America/Lima, when UTC is already 2026-12-21.
     * Booking the same Lima calendar day must still be allowed.
     */
    private static final Clock AFTER_19_LIMA = Clock.fixed(
            Instant.parse("2026-12-21T01:30:00Z"), ZoneOffset.UTC);

    @Mock
    private ConsultaDao consultaDao;
    @Mock
    private DoctorDao doctorDao;
    @Mock
    private PacienteDao pacienteDao;

    private CitaService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new CitaService(consultaDao, doctorDao, pacienteDao, LIMA_MORNING);
        usuario = new Usuario();
        usuario.setId(7);
        usuario.setNombre("Ana");
        usuario.setApellido("Lopez");
        usuario.setDni("40111222");
        usuario.setCorreo("ana.lopez@exampleclinic.test");
    }

    @Test
    void rechazaCitaEnElPasadoSegunRelojDeLima() {
        CitaService.ReservaRequest request = reservaBase();
        request.fecha = "2026-12-21";
        request.hora = "09:00";

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, request));
        assertEquals(400, error.getHttpStatus());
        assertTrue(error.getMessage().contains("futuras"));
    }

    @Test
    void rechazaCitaEnLaHoraActualDeLima() {
        CitaService.ReservaRequest request = reservaBase();
        request.fecha = "2026-12-21";
        request.hora = "10:00";

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, request));
        assertEquals(400, error.getHttpStatus());
    }

    @Test
    void despuesDeLas19EnLimaAunPermiteCitaFuturaDelMismoDiaAunqueUtcSeaElDiaSiguiente()
            throws Exception {
        service = new CitaService(consultaDao, doctorDao, pacienteDao, AFTER_19_LIMA);
        stubReservaExitosa("2026-12-20", "21:00", "Domingo");

        CitaService.ReservaRequest request = reservaBase();
        request.fecha = "2026-12-20";
        request.hora = "21:00";

        Map<String, Object> result = service.reservar(usuario, request);

        assertEquals(true, result.get("estado"));
        ArgumentCaptor<Consulta> captor = ArgumentCaptor.forClass(Consulta.class);
        verify(consultaDao).registrarCita(captor.capture());
        assertEquals("2026-12-20", captor.getValue().getFecha());
        assertEquals("21:00", captor.getValue().getHora());
    }

    @Test
    void despuesDeLas19EnLimaRechazaHoraYaPasadaDelMismoDia() {
        service = new CitaService(consultaDao, doctorDao, pacienteDao, AFTER_19_LIMA);
        CitaService.ReservaRequest request = reservaBase();
        request.fecha = "2026-12-20";
        request.hora = "19:00";

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, request));
        assertEquals(400, error.getHttpStatus());
    }

    @Test
    void rechazaMedicoInactivoOInexistente() throws Exception {
        when(doctorDao.obtenerActivoPorId(3)).thenReturn(null);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals(400, error.getHttpStatus());
        verify(consultaDao, never()).registrarCita(any());
    }

    @Test
    void rechazaHorarioFueraDeLaAgendaActiva() throws Exception {
        when(doctorDao.obtenerActivoPorId(3)).thenReturn(doctorActivo());
        when(doctorDao.horarioActivoExiste(3, "Martes", "08:00")).thenReturn(false);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals(400, error.getHttpStatus());
        assertTrue(error.getMessage().contains("agenda"));
    }

    @Test
    void rechazaTipoReservaInvalido() {
        CitaService.ReservaRequest request = reservaBase();
        request.tipoReserva = "otro";

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, request));
        assertEquals(400, error.getHttpStatus());
    }

    @Test
    void rechazaMetodoPagoInvalido() {
        CitaService.ReservaRequest request = reservaBase();
        request.metodoPago = "tarjeta";

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, request));
        assertEquals(400, error.getHttpStatus());
    }

    @Test
    void rechazaHorarioYaOcupadoAntesDeInsertar() throws Exception {
        stubDoctorYAgenda("2026-12-22", "08:00", "Martes");
        when(consultaDao.obtenerOCrearPacienteTitular(usuario)).thenReturn(15);
        when(doctorDao.estaOcupado(3, "2026-12-22", "08:00")).thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals(409, error.getHttpStatus());
        verify(consultaDao, never()).registrarCita(any());
    }

    @Test
    void choqueConcurrenteDeUnicidadSeTraduceAConflicto409() throws Exception {
        stubReservaListaParaInsertar();
        when(consultaDao.registrarCita(any(Consulta.class)))
                .thenThrow(new SQLException(
                        "Cannot insert duplicate key row in object 'dbo.Consultas' with unique index 'UX_Consultas_DoctorFechaHora_Activas'.",
                        "23000",
                        2601));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals(409, error.getHttpStatus());
        assertTrue(error.getMessage().contains("ya no está disponible"));
    }

    @Test
    void calculaPrecioIgvYTotalEnElServidor() throws Exception {
        stubReservaExitosa("2026-12-22", "08:00", "Martes");
        when(doctorDao.obtenerPrecioActivo(3)).thenReturn(new BigDecimal("80.00"));

        Map<String, Object> result = service.reservar(usuario, reservaBase());

        assertEquals(new BigDecimal("80.00"), result.get("subtotal"));
        assertEquals(new BigDecimal("14.40"), result.get("igv"));
        assertEquals(new BigDecimal("94.40"), result.get("total"));
    }

    @Test
    void generaCodigoDeReservaEnElServidor() throws Exception {
        stubReservaExitosa("2026-12-22", "08:00", "Martes");

        Map<String, Object> result = service.reservar(usuario, reservaBase());

        String codigo = (String) result.get("codigoReserva");
        assertTrue(codigo.matches("HP-[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{8}"));
        ArgumentCaptor<Consulta> captor = ArgumentCaptor.forClass(Consulta.class);
        verify(consultaDao).registrarCita(captor.capture());
        assertEquals(codigo, captor.getValue().getCodigoReserva());
        assertEquals("Reservada", captor.getValue().getEstado());
    }

    @Test
    void reintentaCuandoElCodigoDeReservaChoca() throws Exception {
        stubReservaListaParaInsertar();
        when(consultaDao.registrarCita(any(Consulta.class)))
                .thenThrow(new SQLException(
                        "Violation of UNIQUE KEY constraint 'UQ_Consultas_codigo_reserva'.",
                        "23000",
                        2627))
                .thenReturn(44);

        Map<String, Object> result = service.reservar(usuario, reservaBase());
        assertEquals(44, result.get("citaId"));
        assertTrue(((String) result.get("codigoReserva")).startsWith("HP-"));
    }

    @Test
    void pagoInmediatoQuedaComoSimulacionDeclarada() throws Exception {
        stubReservaExitosa("2026-12-22", "08:00", "Martes");
        CitaService.ReservaRequest request = reservaBase();
        request.metodoPago = "inmediato";

        Map<String, Object> result = service.reservar(usuario, request);

        assertEquals("Pagado (simulado)", result.get("estadoPago"));
        assertEquals(true, result.get("simulacionPago"));
    }

    @Test
    void pagoPresencialQuedaPendiente() throws Exception {
        stubReservaExitosa("2026-12-22", "08:00", "Martes");
        CitaService.ReservaRequest request = reservaBase();
        request.metodoPago = "presencial";

        Map<String, Object> result = service.reservar(usuario, request);

        assertEquals("Pendiente", result.get("estadoPago"));
        assertEquals(false, result.get("simulacionPago"));
    }

    @Test
    void reservaFamiliarRechazaPacienteDeOtraCuenta() throws Exception {
        stubDoctorYAgenda("2026-12-22", "08:00", "Martes");
        when(consultaDao.pacientePerteneceAUsuario(99, 7)).thenReturn(false);

        CitaService.ReservaRequest request = reservaBase();
        request.tipoReserva = "familiar";
        request.pacienteId = 99;

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, request));
        assertEquals(403, error.getHttpStatus());
        verify(consultaDao, never()).registrarCita(any());
    }

    @Test
    void reservaFamiliarAceptaPacienteDeLaCuenta() throws Exception {
        stubReservaExitosaFamiliar();

        CitaService.ReservaRequest request = reservaBase();
        request.tipoReserva = "familiar";
        request.pacienteId = 21;

        Map<String, Object> result = service.reservar(usuario, request);
        assertEquals(true, result.get("estado"));
        ArgumentCaptor<Consulta> captor = ArgumentCaptor.forClass(Consulta.class);
        verify(consultaDao).registrarCita(captor.capture());
        assertEquals(21, captor.getValue().getPacienteId());
        verify(consultaDao).pacientePerteneceAUsuario(21, 7);
    }

    @Test
    void cancelarSoloUsaElUsuarioDeLaSesion() throws Exception {
        when(consultaDao.cancelarCita("HP-ABC12345", 7)).thenReturn(true);
        when(consultaDao.cancelarCita("HP-ABC12345", 8)).thenReturn(false);

        assertTrue(service.cancelar("HP-ABC12345", 7));
        assertFalse(service.cancelar("HP-ABC12345", 8));
        verify(consultaDao).cancelarCita("HP-ABC12345", 7);
        verify(consultaDao).cancelarCita("HP-ABC12345", 8);
    }

    @Test
    void falloDeBaseAlReservarSePropagaSinInformarExito() throws Exception {
        stubReservaListaParaInsertar();
        when(consultaDao.registrarCita(any(Consulta.class)))
                .thenThrow(new SQLException("connection reset"));

        SQLException error = assertThrows(SQLException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals("connection reset", error.getMessage());
    }

    @Test
    void rechazaMotivoDeConsultaVacio() {
        CitaService.ReservaRequest request = reservaBase();
        request.motivo = "   ";

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, request));
        assertEquals(400, error.getHttpStatus());
        assertEquals("El motivo de consulta es obligatorio.", error.getMessage());
    }

    @Test
    void rechazaDobleReservaDelMismoPacienteConMensajeDeHoraYMedico() throws Exception {
        stubDoctorYAgenda("2026-12-22", "08:00", "Martes");
        when(consultaDao.obtenerOCrearPacienteTitular(usuario)).thenReturn(15);
        when(consultaDao.buscarCitaActivaPaciente(15, "2026-12-22", "08:00"))
                .thenReturn(Map.of("hora", "08:00", "doctorNombre", "Mateo Ríos"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals(409, error.getHttpStatus());
        assertEquals("Este paciente ya tiene una cita programada a las 08:00 con el Dr. Mateo Ríos.",
                error.getMessage());
        verify(consultaDao, never()).registrarCita(any());
    }

    @Test
    void reservaTitularConDniYaUsadoPorOtraCuentaDevuelveErrorDeNegocio() throws Exception {
        stubDoctorYAgenda("2026-12-22", "08:00", "Martes");
        when(consultaDao.obtenerOCrearPacienteTitular(usuario)).thenThrow(new SQLException(
                "Violation of UNIQUE KEY constraint 'UQ_Pacientes_DNI'. Cannot insert duplicate key in object 'dbo.Pacientes'.",
                "23000",
                2627));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals(409, error.getHttpStatus());
        assertEquals(CitaService.DNI_OCUPADO_RESERVA, error.getMessage());
        assertFalse(error.getMessage().toLowerCase().contains("ana"));
        verify(consultaDao, never()).registrarCita(any());
    }

    @Test
    void reservaTitularRechazaDniYaRegistradoComoPacienteDeOtraCuenta() throws Exception {
        stubDoctorYAgenda("2026-12-22", "08:00", "Martes");
        Paciente ajeno = new Paciente();
        ajeno.setDni("40111222");
        ajeno.setUsuarioId(99);
        ajeno.setActivo(true);
        when(pacienteDao.buscarPorDni("40111222")).thenReturn(ajeno);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.reservar(usuario, reservaBase()));
        assertEquals(409, error.getHttpStatus());
        assertEquals(CitaService.DNI_OCUPADO_RESERVA, error.getMessage());
        verify(consultaDao, never()).obtenerOCrearPacienteTitular(usuario);
        verify(consultaDao, never()).registrarCita(any());
    }

    @Test
    void falloDeBaseAlCancelarSePropaga() throws Exception {
        when(consultaDao.cancelarCita(anyString(), anyInt()))
                .thenThrow(new SQLException("timeout"));

        assertThrows(SQLException.class, () -> service.cancelar("HP-ABC12345", 7));
    }

    private CitaService.ReservaRequest reservaBase() {
        CitaService.ReservaRequest request = new CitaService.ReservaRequest();
        request.tipoReserva = "titular";
        request.doctorId = 3;
        request.fecha = "2026-12-22";
        request.hora = "08:00";
        request.motivo = "Control";
        request.metodoPago = "presencial";
        request.pacienteId = 0;
        return request;
    }

    private Doctor doctorActivo() {
        Doctor doctor = new Doctor();
        doctor.setId(3);
        doctor.setNombre("Elena Vargas");
        doctor.setActivo(true);
        doctor.setPrecio(80.00);
        return doctor;
    }

    private void stubDoctorYAgenda(String fecha, String hora, String dia) throws SQLException {
        when(doctorDao.obtenerActivoPorId(3)).thenReturn(doctorActivo());
        when(doctorDao.horarioActivoExiste(3, dia, hora)).thenReturn(true);
    }

    private void stubReservaListaParaInsertar() throws SQLException {
        stubDoctorYAgenda("2026-12-22", "08:00", "Martes");
        when(doctorDao.estaOcupado(3, "2026-12-22", "08:00")).thenReturn(false);
        when(consultaDao.obtenerOCrearPacienteTitular(usuario)).thenReturn(15);
        when(doctorDao.obtenerPrecioActivo(3)).thenReturn(new BigDecimal("80.00"));
    }

    private void stubReservaExitosa(String fecha, String hora, String dia) throws SQLException {
        when(doctorDao.obtenerActivoPorId(3)).thenReturn(doctorActivo());
        when(doctorDao.horarioActivoExiste(3, dia, hora)).thenReturn(true);
        when(doctorDao.estaOcupado(3, fecha, hora)).thenReturn(false);
        when(consultaDao.obtenerOCrearPacienteTitular(usuario)).thenReturn(15);
        when(doctorDao.obtenerPrecioActivo(3)).thenReturn(new BigDecimal("80.00"));
        when(consultaDao.registrarCita(any(Consulta.class))).thenReturn(44);
    }

    private void stubReservaExitosaFamiliar() throws SQLException {
        stubDoctorYAgenda("2026-12-22", "08:00", "Martes");
        when(doctorDao.estaOcupado(3, "2026-12-22", "08:00")).thenReturn(false);
        when(consultaDao.pacientePerteneceAUsuario(21, 7)).thenReturn(true);
        when(doctorDao.obtenerPrecioActivo(3)).thenReturn(new BigDecimal("80.00"));
        when(consultaDao.registrarCita(any(Consulta.class))).thenReturn(44);
    }
}
