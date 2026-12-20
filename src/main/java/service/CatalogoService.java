package service;

import dao.DoctorDao;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * Read-only catalog of specialties, doctors, and schedules.
 */
public class CatalogoService {

    private final DoctorDao doctorDao;

    public CatalogoService() {
        this(new DoctorDao());
    }

    public CatalogoService(DoctorDao doctorDao) {
        this.doctorDao = doctorDao;
    }

    public List<String> listarEspecialidades() throws SQLException {
        return doctorDao.listarEspecialidades();
    }

    public List<Map<String, Object>> listarDoctoresPorEspecialidad(String especialidad)
            throws SQLException, BusinessException {
        if (especialidad == null || especialidad.isBlank()) {
            throw new BusinessException(400, "Parámetro 'especialidad' requerido.");
        }
        return doctorDao.listarDoctoresPorEspecialidad(especialidad.trim());
    }

    public Map<String, List<String>> listarHorariosPorDoctor(int doctorId)
            throws SQLException, BusinessException {
        if (doctorId <= 0) {
            throw new BusinessException(400, "Parámetro 'doctorId' requerido.");
        }
        if (doctorDao.obtenerActivoPorId(doctorId) == null) {
            throw new BusinessException(404, "El médico no está disponible.");
        }
        return doctorDao.listarHorariosPorDoctor(doctorId);
    }
}
