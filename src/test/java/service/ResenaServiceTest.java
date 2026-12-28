package service;

import dao.ConsultaDao;
import dao.DoctorDao;
import dao.ResenaDao;
import models.Consulta;
import models.Resena;
import models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResenaServiceTest {

    @Mock
    private ResenaDao resenaDao;
    @Mock
    private ConsultaDao consultaDao;
    @Mock
    private DoctorDao doctorDao;

    private ResenaService service;
    private Usuario titular;

    @BeforeEach
    void setUp() {
        service = new ResenaService(resenaDao, consultaDao, doctorDao);
        titular = new Usuario();
        titular.setId(7);
        titular.setRol("titular");
    }

    @Test
    void soloPermiteCalificarCitasCompletadas() throws Exception {
        when(consultaDao.obtenerPorId(44)).thenReturn(cita("Reservada"));
        when(consultaDao.consultaPerteneceATitular(44, 7)).thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(titular, 44, 5, "Excelente"));
        assertEquals(409, error.getHttpStatus());
        verify(resenaDao, never()).registrar(any());
    }

    @Test
    void rechazaCalificacionDeCitaAjena() throws Exception {
        when(consultaDao.obtenerPorId(44)).thenReturn(cita("Completada"));
        when(consultaDao.consultaPerteneceATitular(44, 7)).thenReturn(false);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(titular, 44, 4, null));
        assertEquals(403, error.getHttpStatus());
        verify(resenaDao, never()).registrar(any());
    }

    @Test
    void rechazaPuntuacionFueraDeRango() {
        BusinessException baja = assertThrows(BusinessException.class,
                () -> service.registrar(titular, 44, 0, null));
        BusinessException alta = assertThrows(BusinessException.class,
                () -> service.registrar(titular, 44, 6, null));
        assertEquals(400, baja.getHttpStatus());
        assertEquals(400, alta.getHttpStatus());
    }

    @Test
    void duplicadoDevuelve409() throws Exception {
        when(consultaDao.obtenerPorId(44)).thenReturn(cita("Completada"));
        when(consultaDao.consultaPerteneceATitular(44, 7)).thenReturn(true);
        when(resenaDao.existePorConsulta(44)).thenReturn(true);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.registrar(titular, 44, 5, "Otra vez"));
        assertEquals(409, error.getHttpStatus());
        verify(doctorDao, never()).recalcularRating(3);
    }

    @Test
    void alGuardarRecalculaElRatingDelMedico() throws Exception {
        when(consultaDao.obtenerPorId(44)).thenReturn(cita("Completada"));
        when(consultaDao.consultaPerteneceATitular(44, 7)).thenReturn(true);
        when(resenaDao.existePorConsulta(44)).thenReturn(false);
        when(resenaDao.registrar(any(Resena.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> result = service.registrar(titular, 44, 5, "  Muy buena atención  ");

        assertEquals(true, result.get("estado"));
        ArgumentCaptor<Resena> captor = ArgumentCaptor.forClass(Resena.class);
        verify(resenaDao).registrar(captor.capture());
        assertEquals(5, captor.getValue().getPuntuacion());
        assertEquals("Muy buena atención", captor.getValue().getComentario());
        verify(doctorDao).recalcularRating(3);
    }

    private Consulta cita(String estado) {
        Consulta consulta = new Consulta();
        consulta.setId(44);
        consulta.setPacienteId(15);
        consulta.setDoctorId(3);
        consulta.setEstado(estado);
        return consulta;
    }
}
