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
        when(pacienteDao.existePaciente("40555666", 7)).thenReturn(false);
        doThrow(new SQLException("insert failed")).when(pacienteDao).agregarPaciente(paciente);

        SQLException error = assertThrows(SQLException.class, () -> service.registrar(paciente));
        assertEquals("insert failed", error.getMessage());
    }

    @Test
    void registrarRechazaDuplicadoSinInsertar() throws Exception {
        Paciente paciente = paciente();
        when(pacienteDao.existePaciente("40555666", 7)).thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class, () -> service.registrar(paciente));
        assertEquals(409, error.getHttpStatus());
        verify(pacienteDao, never()).agregarPaciente(paciente);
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
