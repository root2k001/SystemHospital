package service;

import dao.ConsultaDao;
import dao.PacienteDao;
import dao.UsuariosDao;
import models.Consulta;
import models.Paciente;
import models.Usuario;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Doctor agenda: each physician only sees and completes their own appointments.
 */
public class AgendaMedicaService {

    private final ConsultaDao consultaDao;
    private final PacienteDao pacienteDao;
    private final UsuariosDao usuariosDao;
    private final UsuarioService usuarioService;

    public AgendaMedicaService() {
        this(new ConsultaDao(), new PacienteDao(), new UsuariosDao(), new UsuarioService());
    }

    public AgendaMedicaService(ConsultaDao consultaDao) {
        this(consultaDao, new PacienteDao(), new UsuariosDao(), new UsuarioService());
    }

    public AgendaMedicaService(ConsultaDao consultaDao, PacienteDao pacienteDao,
                               UsuariosDao usuariosDao, UsuarioService usuarioService) {
        this.consultaDao = consultaDao;
        this.pacienteDao = pacienteDao;
        this.usuariosDao = usuariosDao;
        this.usuarioService = usuarioService;
    }

    public List<Map<String, Object>> listar(int doctorId) throws SQLException, BusinessException {
        if (doctorId <= 0) {
            throw new BusinessException(403, "La cuenta médica no está vinculada a un doctor.");
        }
        return consultaDao.listarPorDoctor(doctorId);
    }

    public void completar(int consultaId, int doctorId) throws SQLException, BusinessException {
        Consulta consulta = citaDelMedico(consultaId, doctorId);
        if ("Cancelada".equalsIgnoreCase(consulta.getEstado())) {
            throw new BusinessException(409, "No se puede completar una cita cancelada.");
        }
        if ("Completada".equalsIgnoreCase(consulta.getEstado())) {
            throw new BusinessException(409, "La cita ya está marcada como completada.");
        }
        if (!"Reservada".equalsIgnoreCase(consulta.getEstado())) {
            throw new BusinessException(409, "Solo se pueden completar citas reservadas.");
        }

        boolean actualizada = consultaDao.completarCita(consultaId, doctorId);
        if (!actualizada) {
            throw new BusinessException(409, "No se pudo completar la cita.");
        }
    }

    public Map<String, Object> obtenerDatosClinicos(int consultaId, int doctorId)
            throws SQLException, BusinessException {
        Consulta consulta = citaDelMedico(consultaId, doctorId);
        Paciente paciente = pacienteDao.buscarPorId(consulta.getPacienteId());
        if (paciente == null) {
            throw new BusinessException(404, "No se encontró el paciente de la cita.");
        }
        return datosClinicosDe(paciente);
    }

    public Map<String, Object> actualizarDatosClinicos(int consultaId, int doctorId,
                                                      String peso, String altura, String tipoSangre)
            throws SQLException, BusinessException {
        Consulta consulta = citaDelMedico(consultaId, doctorId);
        Paciente paciente = pacienteDao.buscarPorId(consulta.getPacienteId());
        if (paciente == null) {
            throw new BusinessException(404, "No se encontró el paciente de la cita.");
        }

        UsuarioService.DatosClinicos normalizados = usuarioService.normalizarDatosClinicos(peso, altura, tipoSangre);
        if (esTitular(paciente)) {
            usuarioService.actualizarDatosClinicos(
                    paciente.getUsuarioId(), normalizados.peso(), normalizados.altura(), normalizados.tipoSangre());
        } else {
            boolean actualizado = pacienteDao.actualizarDatosClinicos(
                    paciente.getId(),
                    normalizados.peso(),
                    normalizados.altura(),
                    normalizados.tipoSangre());
            if (!actualizado) {
                throw new BusinessException(500, "No se actualizaron los datos clínicos.");
            }
        }
        return obtenerDatosClinicos(consultaId, doctorId);
    }

    private Consulta citaDelMedico(int consultaId, int doctorId) throws SQLException, BusinessException {
        if (doctorId <= 0) {
            throw new BusinessException(403, "La cuenta médica no está vinculada a un doctor.");
        }
        if (consultaId <= 0) {
            throw new BusinessException(400, "El identificador de la cita es obligatorio.");
        }

        Consulta consulta = consultaDao.obtenerPorId(consultaId);
        if (consulta == null) {
            throw new BusinessException(404, "No se encontró la cita.");
        }
        if (consulta.getDoctorId() != doctorId) {
            throw new BusinessException(403, "No puedes acceder a una cita de otro médico.");
        }
        return consulta;
    }

    private Map<String, Object> datosClinicosDe(Paciente paciente) throws SQLException {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("pacienteId", paciente.getId());
        datos.put("parentesco", paciente.getParentesco());
        datos.put("titular", esTitular(paciente));
        if (esTitular(paciente)) {
            Usuario usuario = usuariosDao.obtenerPorId(paciente.getUsuarioId());
            datos.put("peso", usuario == null || usuario.getPeso() == null ? "" : usuario.getPeso());
            datos.put("altura", usuario == null || usuario.getAltura() == null ? "" : usuario.getAltura());
            datos.put("tipoDeSangre", usuario == null || usuario.getTipoDeSangre() == null ? "" : usuario.getTipoDeSangre());
        } else {
            datos.put("peso", paciente.getPeso() == null ? "" : paciente.getPeso());
            datos.put("altura", paciente.getAltura() == null ? "" : paciente.getAltura());
            datos.put("tipoDeSangre", paciente.getTipoDeSangre() == null ? "" : paciente.getTipoDeSangre());
        }
        return datos;
    }

    private boolean esTitular(Paciente paciente) {
        return paciente.getParentesco() != null && "titular".equalsIgnoreCase(paciente.getParentesco().trim());
    }
}
