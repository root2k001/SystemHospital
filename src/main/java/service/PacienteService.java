package service;

import configuraciones.PeruTime;
import dao.ConsultaDao;
import dao.PacienteDao;
import dao.UsuariosDao;
import models.Paciente;

import java.sql.SQLException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Patient records owned by the signed-in account holder.
 */
public class PacienteService {

    private static final int PARENTESCO_MAX = 40;
    private static final int GENERO_MAX = 20;
    private static final int APELLIDO_MAX = 80;
    private static final int NOMBRE_MAX = 100;
    private static final int DIRECCION_MAX = 200;
    private static final int MOTIVO_MAX = 250;

    private final PacienteDao pacienteDao;
    private final ConsultaDao consultaDao;
    private final UsuariosDao usuariosDao;
    private final Clock clock;

    public PacienteService() {
        this(new PacienteDao(), new ConsultaDao(), new UsuariosDao(), Clock.system(PeruTime.ZONE));
    }

    public PacienteService(PacienteDao pacienteDao, ConsultaDao consultaDao) {
        this(pacienteDao, consultaDao, new UsuariosDao(), Clock.system(PeruTime.ZONE));
    }

    public PacienteService(PacienteDao pacienteDao, ConsultaDao consultaDao, Clock clock) {
        this(pacienteDao, consultaDao, new UsuariosDao(), clock);
    }

    public PacienteService(PacienteDao pacienteDao, ConsultaDao consultaDao, UsuariosDao usuariosDao, Clock clock) {
        this.pacienteDao = pacienteDao;
        this.consultaDao = consultaDao;
        this.usuariosDao = usuariosDao;
        this.clock = clock;
    }

    public List<Map<String, Object>> listar(int usuarioId) throws SQLException {
        return pacienteDao.obtenerTodosLosPacientes(usuarioId);
    }

    public Map<String, Object> stats(int usuarioId) throws SQLException {
        List<Map<String, Object>> pacientes = pacienteDao.obtenerTodosLosPacientes(usuarioId);
        List<Map<String, Object>> citas = consultaDao.listarPorUsuario(usuarioId);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalPacientes", pacientes.size());
        stats.put("totalCitas", citas.size());
        return stats;
    }

    public void registrar(Paciente paciente, String dniTitular) throws SQLException, BusinessException {
        validarRegistro(paciente);

        String dni = paciente.getDni();
        String dniTitularNorm = dniTitular == null ? "" : dniTitular.trim();
        if (!dniTitularNorm.isEmpty() && dniTitularNorm.equals(dni)) {
            throw new BusinessException(409,
                    "El DNI del familiar no puede ser el mismo que el del titular de la cuenta.");
        }
        if (usuariosDao.existeDni(dni)) {
            throw new BusinessException(409, "No se puede registrar un familiar con ese DNI.");
        }

        Paciente existente = pacienteDao.buscarPorDni(dni);
        if (existente != null && existente.isActivo()) {
            throw new BusinessException(409, "Ya existe un paciente registrado con ese DNI.");
        }
        if (existente != null && !existente.isActivo()) {
            if (existente.getUsuarioId() != paciente.getUsuarioId()) {
                throw new BusinessException(409, "No se puede registrar un familiar con ese DNI.");
            }
            if (esPacienteTitular(existente)) {
                throw new BusinessException(409,
                        "No se puede reasignar el paciente titular de otra cuenta.");
            }
            boolean reactivado = pacienteDao.reactivarYVincular(paciente);
            if (!reactivado) {
                throw new BusinessException(409, "Ya existe un paciente registrado con ese DNI.");
            }
            return;
        }

        try {
            pacienteDao.agregarPaciente(paciente);
        } catch (SQLException e) {
            if (esViolacionUnicidad(e)) {
                throw new BusinessException(409, "Ya existe un paciente registrado con ese DNI.");
            }
            throw e;
        }
    }

    public void editar(Paciente paciente, int usuarioId) throws SQLException, BusinessException {
        validarEdicion(paciente);
        boolean actualizado = pacienteDao.editarPaciente(paciente, usuarioId);
        if (!actualizado) {
            throw new BusinessException(404, "No se encontró el paciente o no se actualizó.");
        }
    }

    public void eliminar(String dni, int usuarioId, String dniTitular) throws SQLException, BusinessException {
        if (dni == null || dni.isBlank()) {
            throw new BusinessException(400, "El DNI del paciente es obligatorio.");
        }
        String dniNorm = dni.trim();
        String dniTitularNorm = dniTitular == null ? "" : dniTitular.trim();
        if (!dniTitularNorm.isEmpty() && dniTitularNorm.equals(dniNorm)) {
            throw new BusinessException(409, "No se puede eliminar el paciente titular de la cuenta.");
        }

        Paciente existente = pacienteDao.buscarPorDniYUsuario(dniNorm, usuarioId);
        if (existente == null || !existente.isActivo()) {
            throw new BusinessException(404, "No se encontró el paciente.");
        }
        if (esPacienteTitular(existente)) {
            throw new BusinessException(409, "No se puede eliminar el paciente titular de la cuenta.");
        }

        boolean archivado = pacienteDao.archivarPaciente(dniNorm, usuarioId);
        if (!archivado) {
            throw new BusinessException(404, "No se encontró el paciente.");
        }
    }

    private void validarRegistro(Paciente paciente) throws BusinessException {
        if (paciente == null) {
            throw new BusinessException(400, "Faltan datos obligatorios del paciente.");
        }
        String parentesco = Validaciones.requerido(paciente.getParentesco(), "El parentesco es obligatorio.");
        String dni = Validaciones.dni(paciente.getDni());
        String sexo = Validaciones.requerido(paciente.getSexo(), "El género es obligatorio.");
        String apellidoPat = Validaciones.requerido(paciente.getApellidoPat(), "El apellido paterno es obligatorio.");
        String apellidoMat = Validaciones.requerido(paciente.getApellidoMat(), "El apellido materno es obligatorio.");
        String nombre = Validaciones.requerido(paciente.getNombre(), "El nombre es obligatorio.");
        String fecha = Validaciones.fechaNacimientoOpcional(paciente.getFecha(), clock);
        if (fecha.isEmpty()) {
            throw new BusinessException(400, "La fecha de nacimiento es obligatoria.");
        }
        String correo = Validaciones.correoOpcional(paciente.getCorreo());
        String telefono = Validaciones.telefonoOpcional(paciente.getTelefono());
        String direccion = paciente.getDireccion() == null ? "" : paciente.getDireccion().trim();
        String consulta = paciente.getConsulta() == null ? "" : paciente.getConsulta().trim();

        Validaciones.maxLength(parentesco, PARENTESCO_MAX, "El parentesco es demasiado largo.");
        Validaciones.maxLength(sexo, GENERO_MAX, "El género es demasiado largo.");
        Validaciones.maxLength(apellidoPat, APELLIDO_MAX, "El apellido paterno es demasiado largo.");
        Validaciones.maxLength(apellidoMat, APELLIDO_MAX, "El apellido materno es demasiado largo.");
        Validaciones.maxLength(nombre, NOMBRE_MAX, "El nombre es demasiado largo.");
        Validaciones.maxLength(direccion, DIRECCION_MAX, "La dirección es demasiado larga.");
        Validaciones.maxLength(consulta, MOTIVO_MAX, "El motivo de consulta es demasiado largo.");

        paciente.setParentesco(parentesco);
        paciente.setDni(dni);
        paciente.setSexo(sexo);
        paciente.setApellidoPat(apellidoPat);
        paciente.setApellidoMat(apellidoMat);
        paciente.setNombre(nombre);
        paciente.setFecha(fecha);
        paciente.setCorreo(correo);
        paciente.setTelefono(telefono);
        paciente.setDireccion(direccion);
        paciente.setConsulta(consulta);
        paciente.setActivo(true);
    }

    private void validarEdicion(Paciente paciente) throws BusinessException {
        if (paciente == null) {
            throw new BusinessException(400, "Faltan datos obligatorios del paciente.");
        }
        String dni = Validaciones.dni(paciente.getDni());
        String parentesco = Validaciones.requerido(paciente.getParentesco(), "El parentesco es obligatorio.");
        String correo = Validaciones.correoOpcional(paciente.getCorreo());
        String fecha = Validaciones.fechaNacimientoOpcional(paciente.getFecha(), clock);
        String telefono = Validaciones.telefonoOpcional(paciente.getTelefono());
        String direccion = paciente.getDireccion() == null ? "" : paciente.getDireccion().trim();

        Validaciones.maxLength(parentesco, PARENTESCO_MAX, "El parentesco es demasiado largo.");
        Validaciones.maxLength(direccion, DIRECCION_MAX, "La dirección es demasiado larga.");

        paciente.setDni(dni);
        paciente.setParentesco(parentesco);
        paciente.setCorreo(correo);
        paciente.setFecha(fecha);
        paciente.setTelefono(telefono);
        paciente.setDireccion(direccion);
    }

    private boolean esPacienteTitular(Paciente paciente) {
        return paciente.getParentesco() != null && "titular".equalsIgnoreCase(paciente.getParentesco().trim());
    }

    private boolean esViolacionUnicidad(SQLException e) {
        int code = e.getErrorCode();
        if (code == 2601 || code == 2627) {
            return true;
        }
        String message = e.getMessage();
        return message != null && (message.contains("UQ_Pacientes_DNI")
                || message.contains("UQ_Pacientes_usuario_DNI"));
    }
}
