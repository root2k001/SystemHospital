package service;

import dao.ConsultaDao;
import dao.DoctorDao;
import dao.ResenaDao;
import models.Consulta;
import models.Resena;
import models.Usuario;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Patient reviews for completed appointments, with automatic doctor rating updates.
 */
public class ResenaService {

    private static final int COMENTARIO_MAX = 500;

    private final ResenaDao resenaDao;
    private final ConsultaDao consultaDao;
    private final DoctorDao doctorDao;

    public ResenaService() {
        this(new ResenaDao(), new ConsultaDao(), new DoctorDao());
    }

    public ResenaService(ResenaDao resenaDao, ConsultaDao consultaDao, DoctorDao doctorDao) {
        this.resenaDao = resenaDao;
        this.consultaDao = consultaDao;
        this.doctorDao = doctorDao;
    }

    public Map<String, Object> registrar(Usuario titular, int consultaId, Integer puntuacion, String comentario)
            throws SQLException, BusinessException {
        if (titular == null || titular.getId() <= 0) {
            throw new BusinessException(401, "Sesión no activa.");
        }
        if (!titular.isTitular()) {
            throw new BusinessException(403, "Solo el titular de la cuenta puede calificar una cita.");
        }
        if (consultaId <= 0) {
            throw new BusinessException(400, "El identificador de la cita es obligatorio.");
        }
        if (puntuacion == null || puntuacion < 1 || puntuacion > 5) {
            throw new BusinessException(400, "La puntuación debe ser un número entero entre 1 y 5.");
        }

        String comentarioNorm = comentario == null ? "" : comentario.trim();
        if (comentarioNorm.length() > COMENTARIO_MAX) {
            throw new BusinessException(400, "El comentario no puede superar los 500 caracteres.");
        }

        Consulta consulta = consultaDao.obtenerPorId(consultaId);
        if (consulta == null) {
            throw new BusinessException(404, "No se encontró la cita.");
        }
        if (!consultaDao.consultaPerteneceATitular(consultaId, titular.getId())) {
            throw new BusinessException(403, "Solo puedes calificar citas de tu cuenta.");
        }
        if (!"Completada".equalsIgnoreCase(consulta.getEstado())) {
            throw new BusinessException(409, "Solo se pueden calificar citas completadas.");
        }
        if (resenaDao.existePorConsulta(consultaId)) {
            throw new BusinessException(409, "Esta cita ya fue calificada.");
        }

        Resena resena = new Resena();
        resena.setConsultaId(consulta.getId());
        resena.setPacienteId(consulta.getPacienteId());
        resena.setDoctorId(consulta.getDoctorId());
        resena.setPuntuacion(puntuacion);
        resena.setComentario(comentarioNorm.isEmpty() ? null : comentarioNorm);

        try {
            resenaDao.registrar(resena);
            doctorDao.recalcularRating(consulta.getDoctorId());
        } catch (SQLException e) {
            if (esViolacionUnicidad(e)) {
                throw new BusinessException(409, "Esta cita ya fue calificada.");
            }
            throw e;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("estado", true);
        result.put("mensaje", "Calificación registrada correctamente.");
        result.put("consultaId", consultaId);
        result.put("puntuacion", puntuacion);
        result.put("comentario", resena.getComentario());
        return result;
    }

    private boolean esViolacionUnicidad(SQLException e) {
        int code = e.getErrorCode();
        return code == 2601 || code == 2627;
    }
}
