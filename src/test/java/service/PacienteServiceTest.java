package service;

import dao.ConsultaDao;
import dao.PacienteDao;
import dao.UsuariosDao;
import models.Paciente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PacienteServiceTest {

    private static final String DNI_TITULAR = "40111222";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T15:00:00Z"), ZoneOffset.UTC);

    @Mock
    private PacienteDao pacienteDao;
    @Mock
    private ConsultaDao consultaDao;
    @Mock
    private UsuariosDao usuariosDao;

    private PacienteService service;

    @BeforeEach
    void setUp() {
        service = new PacienteService(pacienteDao, consultaDao, usuariosDao, CLOCK);
    }

    @Test
    void registrarPropagaFalloDeBaseEnLugarDeInformarExito() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.buscarPorDni("40555666")).thenReturn(null);
        doThrow(new SQLException("insert failed")).when(pacienteDao).agregarPaciente(paciente);

        SQLException error = assertThrows(SQLException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals("insert failed", error.getMessage());
    }

    @Test
    void registrarRechazaDniQueYaExisteEnPacientes() throws Exception {
        Paciente paciente = paciente();
        Paciente activo = paciente();
        activo.setActivo(true);
        when(pacienteDao.buscarPorDni("40555666")).thenReturn(activo);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals(409, error.getHttpStatus());
        assertEquals("Ya existe un paciente registrado con ese DNI.", error.getMessage());
        verify(pacienteDao, never()).agregarPaciente(paciente);
    }

    @Test
    void registrarRechazaDniDelTitularDeLaCuenta() throws Exception {
        Paciente paciente = paciente();
        paciente.setDni(DNI_TITULAR);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals(409, error.getHttpStatus());
        assertEquals("El DNI del familiar no puede ser el mismo que el del titular de la cuenta.",
                error.getMessage());
        verify(pacienteDao, never()).buscarPorDni(DNI_TITULAR);
        verify(pacienteDao, never()).agregarPaciente(paciente);
    }

    @Test
    void registrarTraduceViolacionUnicaAConflicto409() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.buscarPorDni("40555666")).thenReturn(null);
        doThrow(new SQLException(
                "Violation of UNIQUE KEY constraint 'UQ_Pacientes_DNI'.",
                "23000",
                2627)).when(pacienteDao).agregarPaciente(paciente);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals(409, error.getHttpStatus());
        assertEquals("Ya existe un paciente registrado con ese DNI.", error.getMessage());
    }

    @Test
    void registrarAceptaDniNuevoDistintoDelTitular() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.buscarPorDni("40555666")).thenReturn(null);

        service.registrar(paciente, DNI_TITULAR);

        verify(pacienteDao).agregarPaciente(paciente);
    }

    @Test
    void registrarRechazaDniConFormatoInvalido() {
        Paciente paciente = paciente();
        paciente.setDni("123");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals(400, error.getHttpStatus());
        assertEquals("El DNI debe contener exactamente 8 dígitos.", error.getMessage());
    }

    @Test
    void registrarRechazaFechaNacimientoFutura() {
        Paciente paciente = paciente();
        paciente.setFecha("2099-01-01");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals(400, error.getHttpStatus());
        assertEquals("La fecha de nacimiento no puede ser futura.", error.getMessage());
    }

    @Test
    void registrarRechazaCorreoInvalido() {
        Paciente paciente = paciente();
        paciente.setCorreo("correo-malo");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals(400, error.getHttpStatus());
    }

    @Test
    void editarRechazaTelefonoInvalido() {
        Paciente paciente = paciente();
        paciente.setTelefono("abc");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.editar(paciente, 7));
        assertEquals(400, error.getHttpStatus());
        assertEquals("El teléfono no es válido.", error.getMessage());
    }

    @Test
    void editarSinFilasNoSeInformaComoExito() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.editarPaciente(paciente, 7)).thenReturn(false);

        BusinessException error = assertThrows(BusinessException.class, () -> service.editar(paciente, 7));
        assertEquals(404, error.getHttpStatus());
    }

    @Test
    void eliminarArchivaSinBorrarConsultas() throws Exception {
        Paciente existente = paciente();
        existente.setActivo(true);
        when(pacienteDao.buscarPorDniYUsuario("40555666", 7)).thenReturn(existente);
        when(pacienteDao.archivarPaciente("40555666", 7)).thenReturn(true);

        service.eliminar("40555666", 7, DNI_TITULAR);

        verify(pacienteDao).archivarPaciente("40555666", 7);
        verify(pacienteDao, never()).agregarPaciente(existente);
    }

    @Test
    void eliminarRechazaPacienteTitular() throws Exception {
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.eliminar(DNI_TITULAR, 7, DNI_TITULAR));
        assertEquals(409, error.getHttpStatus());
        verify(pacienteDao, never()).archivarPaciente(DNI_TITULAR, 7);
    }

    @Test
    void registrarRechazaDniQuePerteneceAOtraCuenta() throws Exception {
        Paciente paciente = paciente();
        when(usuariosDao.existeDni("40555666")).thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals(409, error.getHttpStatus());
        assertEquals("No se puede registrar un familiar con ese DNI.", error.getMessage());
        verify(pacienteDao, never()).agregarPaciente(paciente);
        verify(pacienteDao, never()).reactivarYVincular(paciente);
    }

    @Test
    void registrarNoReasignaFamiliarArchivadoDeOtraCuenta() throws Exception {
        Paciente archivadoAjeno = paciente();
        archivadoAjeno.setActivo(false);
        archivadoAjeno.setusuarioId(99);
        archivadoAjeno.setParentesco("Padre");
        when(usuariosDao.existeDni("40555666")).thenReturn(false);
        when(pacienteDao.buscarPorDni("40555666")).thenReturn(archivadoAjeno);

        Paciente nuevo = paciente();
        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(nuevo, DNI_TITULAR));
        assertEquals(409, error.getHttpStatus());
        assertEquals("No se puede registrar un familiar con ese DNI.", error.getMessage());
        verify(pacienteDao, never()).reactivarYVincular(nuevo);
        verify(pacienteDao, never()).agregarPaciente(nuevo);
    }

    @Test
    void registrarRevinculaHistorialArchivadoPorDni() throws Exception {
        Paciente archivado = paciente();
        archivado.setActivo(false);
        archivado.setParentesco("Padre");
        when(pacienteDao.buscarPorDni("40555666")).thenReturn(archivado);
        when(pacienteDao.reactivarYVincular(org.mockito.ArgumentMatchers.any(Paciente.class))).thenReturn(true);

        Paciente nuevo = paciente();
        service.registrar(nuevo, DNI_TITULAR);

        verify(pacienteDao).reactivarYVincular(nuevo);
        verify(pacienteDao, never()).agregarPaciente(nuevo);
    }

    private Paciente paciente() {
        Paciente paciente = new Paciente();
        paciente.setDni("40555666");
        paciente.setusuarioId(7);
        paciente.setNombre("Luis");
        paciente.setApellidoPat("Perez");
        paciente.setApellidoMat("Diaz");
        paciente.setParentesco("Padre");
        paciente.setSexo("Masculino");
        paciente.setFecha("1990-05-10");
        paciente.setCorreo("luis.perez@exampleclinic.test");
        paciente.setTelefono("999888777");
        paciente.setDireccion("Av. Demo 123");
        paciente.setConsulta("Control");
        paciente.setActivo(true);
        return paciente;
    }
}
