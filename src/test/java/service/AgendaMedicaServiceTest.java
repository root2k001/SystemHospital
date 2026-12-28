package service;

import dao.ConsultaDao;
import dao.PacienteDao;
import dao.UsuariosDao;
import models.Consulta;
import models.Paciente;
import models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgendaMedicaServiceTest {

    @Mock
    private ConsultaDao consultaDao;
    @Mock
    private PacienteDao pacienteDao;
    @Mock
    private UsuariosDao usuariosDao;

    private AgendaMedicaService service;

    @BeforeEach
    void setUp() {
        service = new AgendaMedicaService(consultaDao, pacienteDao, usuariosDao, new UsuarioService(usuariosDao));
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

    @Test
    void medicoLeeDatosClinicosDeCitaPropiaDeFamiliar() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 1, "Reservada"));
        when(pacienteDao.buscarPorId(15)).thenReturn(familiar());

        Map<String, Object> datos = service.obtenerDatosClinicos(10, 1);

        assertEquals("62.5", datos.get("peso"));
        assertEquals("1.65", datos.get("altura"));
        assertEquals("A+", datos.get("tipoDeSangre"));
        verify(usuariosDao, never()).obtenerPorId(anyInt());
    }

    @Test
    void medicoLeeDatosClinicosDelTitularDesdeUsuarios() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 1, "Reservada"));
        when(pacienteDao.buscarPorId(15)).thenReturn(titular());
        when(usuariosDao.obtenerPorId(7)).thenReturn(usuarioTitular());

        Map<String, Object> datos = service.obtenerDatosClinicos(10, 1);

        assertEquals("70", datos.get("peso"));
        assertEquals("1.7", datos.get("altura"));
        assertEquals("O+", datos.get("tipoDeSangre"));
        assertEquals(true, datos.get("titular"));
    }

    @Test
    void rechazaLeerDatosClinicosDeCitaAjena() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 2, "Reservada"));

        BusinessException error = assertThrows(BusinessException.class, () -> service.obtenerDatosClinicos(10, 1));
        assertEquals(403, error.getHttpStatus());
        verify(pacienteDao, never()).buscarPorId(anyInt());
    }

    @Test
    void actualizaDatosClinicosDeFamiliarPropio() throws Exception {
        Paciente actualizado = familiar();
        actualizado.setPeso("63");
        actualizado.setAltura("1.66");
        actualizado.setTipoDeSangre("B+");
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 1, "Reservada"));
        when(pacienteDao.buscarPorId(15)).thenReturn(familiar(), actualizado);
        when(pacienteDao.actualizarDatosClinicos(15, "63", "1.66", "B+")).thenReturn(true);

        Map<String, Object> datos = service.actualizarDatosClinicos(10, 1, "63", "1.66", "B+");

        assertEquals("63", datos.get("peso"));
        verify(pacienteDao).actualizarDatosClinicos(15, "63", "1.66", "B+");
        verify(usuariosDao, never()).actualizarDatosClinicos(anyInt(), anyString(), anyString(), anyString());
    }

    @Test
    void actualizaDatosClinicosDelTitularEnUsuarios() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 1, "Reservada"));
        when(pacienteDao.buscarPorId(15)).thenReturn(titular());
        when(usuariosDao.actualizarDatosClinicos(7, "1.72", "71", "O-")).thenReturn(true);
        when(usuariosDao.obtenerPorId(7)).thenReturn(usuarioTitularActualizado());

        Map<String, Object> datos = service.actualizarDatosClinicos(10, 1, "71", "1.72", "O-");

        assertEquals("71", datos.get("peso"));
        verify(usuariosDao).actualizarDatosClinicos(7, "1.72", "71", "O-");
        verify(pacienteDao, never()).actualizarDatosClinicos(anyInt(), anyString(), anyString(), anyString());
    }

    @Test
    void rechazaActualizarDatosClinicosDeCitaAjena() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 2, "Reservada"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.actualizarDatosClinicos(10, 1, "70", "1.70", "O+"));
        assertEquals(403, error.getHttpStatus());
        verify(pacienteDao, never()).actualizarDatosClinicos(anyInt(), anyString(), anyString(), anyString());
        verify(usuariosDao, never()).actualizarDatosClinicos(anyInt(), anyString(), anyString(), anyString());
    }

    @Test
    void rechazaDatosClinicosFueraDeRango() throws Exception {
        when(consultaDao.obtenerPorId(10)).thenReturn(cita(10, 1, "Reservada"));
        when(pacienteDao.buscarPorId(15)).thenReturn(familiar());

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.actualizarDatosClinicos(10, 1, "1.5", "1.70", "O+"));
        assertEquals(400, error.getHttpStatus());
        verify(pacienteDao, never()).actualizarDatosClinicos(anyInt(), anyString(), anyString(), anyString());
    }

    private Consulta cita(int id, int doctorId, String estado) {
        Consulta consulta = new Consulta();
        consulta.setId(id);
        consulta.setDoctorId(doctorId);
        consulta.setEstado(estado);
        consulta.setPacienteId(15);
        return consulta;
    }

    private Paciente familiar() {
        Paciente paciente = new Paciente();
        paciente.setId(15);
        paciente.setParentesco("Hijo");
        paciente.setUsuarioId(7);
        paciente.setPeso("62.5");
        paciente.setAltura("1.65");
        paciente.setTipoDeSangre("A+");
        return paciente;
    }

    private Paciente titular() {
        Paciente paciente = new Paciente();
        paciente.setId(15);
        paciente.setParentesco("Titular");
        paciente.setUsuarioId(7);
        return paciente;
    }

    private Usuario usuarioTitular() {
        Usuario usuario = new Usuario();
        usuario.setId(7);
        usuario.setPeso("70");
        usuario.setAltura("1.7");
        usuario.setTipoDeSangre("O+");
        return usuario;
    }

    private Usuario usuarioTitularActualizado() {
        Usuario usuario = usuarioTitular();
        usuario.setPeso("71");
        usuario.setAltura("1.72");
        usuario.setTipoDeSangre("O-");
        return usuario;
    }
}
