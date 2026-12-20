package service;

import dao.ConsultaDao;
import dao.PacienteDao;
import models.Paciente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PacienteServiceTest {

    private static final String DNI_TITULAR = "40111222";

    @Mock
    private PacienteDao pacienteDao;
    @Mock
    private ConsultaDao consultaDao;

    private PacienteService service;

    @BeforeEach
    void setUp() {
        service = new PacienteService(pacienteDao, consultaDao);
    }

    @Test
    void registrarPropagaFalloDeBaseEnLugarDeInformarExito() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.existeDni("40555666")).thenReturn(false);
        when(pacienteDao.existePaciente("40555666", 7)).thenReturn(false);
        doThrow(new SQLException("insert failed")).when(pacienteDao).agregarPaciente(paciente);

        SQLException error = assertThrows(SQLException.class,
                () -> service.registrar(paciente, DNI_TITULAR));
        assertEquals("insert failed", error.getMessage());
    }

    @Test
    void registrarRechazaDniQueYaExisteEnPacientes() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.existeDni("40555666")).thenReturn(true);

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
        verify(pacienteDao, never()).existeDni(DNI_TITULAR);
        verify(pacienteDao, never()).agregarPaciente(paciente);
    }

    @Test
    void registrarTraduceViolacionUnicaAConflicto409() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.existeDni("40555666")).thenReturn(false);
        when(pacienteDao.existePaciente("40555666", 7)).thenReturn(false);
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
        when(pacienteDao.existeDni("40555666")).thenReturn(false);
        when(pacienteDao.existePaciente("40555666", 7)).thenReturn(false);

        service.registrar(paciente, DNI_TITULAR);

        verify(pacienteDao).agregarPaciente(paciente);
    }

    @Test
    void editarSinFilasNoSeInformaComoExito() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.editarPaciente(paciente, 7)).thenReturn(false);

        BusinessException error = assertThrows(BusinessException.class, () -> service.editar(paciente, 7));
        assertEquals(404, error.getHttpStatus());
    }

    @Test
    void eliminarUsaElUsuarioDeLaSesion() throws Exception {
        when(pacienteDao.eliminarPaciente("40555666", 7)).thenReturn(true);
        service.eliminar("40555666", 7);
        verify(pacienteDao).eliminarPaciente("40555666", 7);
    }

    private Paciente paciente() {
        Paciente paciente = new Paciente();
        paciente.setDni("40555666");
        paciente.setusuarioId(7);
        paciente.setNombre("Luis");
        return paciente;
    }
}
