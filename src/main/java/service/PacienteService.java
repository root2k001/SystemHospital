package service;

import dao.ConsultaDao;
import dao.PacienteDao;
import models.Paciente;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Patient records owned by the signed-in account holder.
 */
public class PacienteService {

    private final PacienteDao pacienteDao = new PacienteDao();

    public List<Map<String, Object>> listar(int usuarioId) throws SQLException {
        return PacienteDao.obtenerTodosLosPacientes(usuarioId);
    }

    public Map<String, Object> stats(int usuarioId) throws SQLException {
        List<Map<String, Object>> pacientes = PacienteDao.obtenerTodosLosPacientes(usuarioId);
        List<Map<String, Object>> citas = ConsultaDao.listarPorUsuario(usuarioId);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalPacientes", pacientes.size());
        stats.put("totalCitas", citas.size());
        return stats;
    }

    public void registrar(Paciente paciente) throws SQLException, BusinessException {
        if (pacienteDao.existePaciente(paciente.getDni(), paciente.getusuarioId())) {
            throw new BusinessException(409, "Ya existe un paciente con esos datos.");
        }
        pacienteDao.agregarPaciente(paciente);
    }

    public void editar(Paciente paciente, int usuarioId) throws SQLException, BusinessException {
        boolean actualizado = pacienteDao.editarPaciente(paciente, usuarioId);
        if (!actualizado) {
            throw new BusinessException(404, "No se encontró el paciente o no se actualizó.");
        }
    }

    public void eliminar(String dni, int usuarioId) throws SQLException, BusinessException {
        if (dni == null || dni.isBlank()) {
            throw new BusinessException(400, "El DNI del paciente es obligatorio.");
        }
        boolean eliminado = pacienteDao.eliminarPaciente(dni.trim(), usuarioId);
        if (!eliminado) {
            throw new BusinessException(404, "No se encontró el paciente.");
        }
    }
}
