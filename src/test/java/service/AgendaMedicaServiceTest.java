package service;

import dao.ConsultaDao;
import models.Consulta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgendaMedicaServiceTest {

    @Mock
    private ConsultaDao consultaDao;

    private AgendaMedicaService service;

    @BeforeEach
    void setUp() {
        service = new AgendaMedicaService(consultaDao);
    }

    @Test
    void medicoSoloVeSusPropiasCitas() throws Exception {
        when(consultaDao.listarPorDoctor(1)).thenReturn(List.of(Map.of("id", 10, "doctorId", 1)));

        List<Map<String, Object>> citas = service.listar(1);

        assertEquals(1, citas.size());
        verify(consultaDao).listarPorDoctor(1);
        verify(consultaDao, never()).listarPorDoctor(2);
    }

    @Test
    void marcaComoCompletadaUnaCitaReservadaPropia() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 1, "Reservada"));
        when(consultaDao.completarCita(10, 1)).thenReturn(true);

        service.completar(10, 1);

        verify(consultaDao).completarCita(10, 1);
    }

    @Test
    void rechazaCompletarCitaDeOtroMedico() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 2, "Reservada"));

        BusinessException error = assertThrows(BusinessException.class, () -> service.completar(10, 1));
        assertEquals(403, error.getHttpStatus());
        verify(consultaDao, never()).completarCita(10, 1);
    }

    @Test
    void rechazaCompletarCitaCancelada() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 1, "Cancelada"));

        BusinessException error = assertThrows(BusinessException.class, () -> service.completar(10, 1));
        assertEquals(409, error.getHttpStatus());
        verify(consultaDao, never()).completarCita(10, 1);
    }

    private Consulta cita(int id, int doctorId, String estado) {
        Consulta consulta = new Consulta();
        consulta.setId(id);
        consulta.setDoctorId(doctorId);
        consulta.setEstado(estado);
        consulta.setPacienteId(15);
        return consulta;
    }
}
