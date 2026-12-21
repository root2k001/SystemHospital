package service;

import dao.ConsultaDao;
import models.Consulta;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * Doctor agenda: each physician only sees and completes their own appointments.
 */
public class AgendaMedicaService {

    private final ConsultaDao consultaDao;

    public AgendaMedicaService() {
        this(new ConsultaDao());
    }

    public AgendaMedicaService(ConsultaDao consultaDao) {
        this.consultaDao = consultaDao;
    }

    public List<Map<String, Object>> listar(int doctorId) throws SQLException, BusinessException {
        if (doctorId <= 0) {
            throw new BusinessException(403, "La cuenta médica no está vinculada a un doctor.");
        }
        return consultaDao.listarPorDoctor(doctorId);
    }

    public void completar(int consultaId, int doctorId) throws SQLException, BusinessException {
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
            throw new BusinessException(403, "No puedes completar una cita de otro médico.");
        }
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
}
