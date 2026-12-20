package controladores;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import configuraciones.AppLog;
import dao.ConsultaDao;
import dao.PacienteDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Paciente;
import models.Usuario;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/GestionPacientesServlet")
public class GestionPacientesServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();
        Gson gson = new Gson();

        Usuario sesionUsuario = usuarioDeSesion(request);
        if (sesionUsuario == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print(gson.toJson(Collections.singletonMap("error", "Usuario no autenticado.")));
            return;
        }

        int idUsuario = sesionUsuario.getId();
        String accion = request.getParameter("accion");
        if (accion == null) {
            accion = "pacientes";
        }

        try {
            switch (accion) {
                case "stats": {
                    List<Map<String, Object>> pacs = PacienteDao.obtenerTodosLosPacientes(idUsuario);
                    List<Map<String, Object>> citas = ConsultaDao.listarPorUsuario(idUsuario);
                    Map<String, Object> stats = new LinkedHashMap<>();
                    stats.put("totalPacientes", pacs.size());
                    stats.put("totalCitas", citas.size());
                    out.print(gson.toJson(stats));
                    break;
                }
                default:
                case "pacientes": {
                    List<Map<String, Object>> listaPacientes = PacienteDao.obtenerTodosLosPacientes(idUsuario);
                    out.print(gson.toJson(listaPacientes));
                    break;
                }
            }
            out.flush();
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error interno al consultar pacientes.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print(gson.toJson(Collections.singletonMap("error", "Error interno al procesar la solicitud.")));
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        Usuario sesionUsuario = usuarioDeSesion(request);
        if (sesionUsuario == null) {
            JsonObject err = new JsonObject();
            err.addProperty("estado", false);
            err.addProperty("mensaje", "Sesión no activa.");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(err.toString());
            return;
        }

        try {
            JsonObject jsonObject = JsonParser.parseReader(request.getReader()).getAsJsonObject();
            String accion = jsonObject.get("accion").getAsString();
            switch (accion) {
                case "registrar":
                    regPaciente(jsonObject, sesionUsuario, response);
                    break;
                case "eliminar":
                    eliminarPac(jsonObject, sesionUsuario, response);
                    break;
                case "editar":
                    editarPac(jsonObject, sesionUsuario, response);
                    break;
                default:
                    JsonObject err = new JsonObject();
                    err.addProperty("estado", false);
                    err.addProperty("mensaje", "Acción no reconocida");
                    response.getWriter().write(err.toString());
                    break;
            }
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error interno al procesar pacientes.", e);
            JsonObject err = new JsonObject();
            err.addProperty("estado", false);
            err.addProperty("mensaje", "Error interno al procesar los datos de pacientes.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(err.toString());
        }
    }

    private void editarPac(JsonObject jsonObject, Usuario sesionUsuario, HttpServletResponse response)
            throws IOException {
        JsonObject json = new JsonObject();
        PacienteDao editPac = new PacienteDao();

        try {
            Paciente paciente = new Paciente();
            paciente.setDni(jsonObject.get("DNI").getAsString());
            paciente.setParentesco(jsonObject.get("parentesco").getAsString());
            paciente.setCorreo(jsonObject.get("correo").getAsString());
            paciente.setFecha(jsonObject.get("fechaNac").getAsString());
            paciente.setTelefono(jsonObject.get("telefono").getAsString());
            paciente.setDireccion(jsonObject.get("direccion").getAsString());

            boolean actualizado = editPac.editarPaciente(paciente, sesionUsuario.getId());
            if (actualizado) {
                json.addProperty("estado", true);
                json.addProperty("mensaje", "Paciente actualizado exitosamente.");
            } else {
                json.addProperty("estado", false);
                json.addProperty("mensaje", "No se encontró el paciente o no se actualizó.");
            }
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error al editar paciente.", e);
            json.addProperty("estado", false);
            json.addProperty("mensaje", "Error al procesar la edición del paciente.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(json.toString());
    }

    private void eliminarPac(JsonObject jsonObject, Usuario sesionUsuario, HttpServletResponse response)
            throws IOException {
        JsonObject json = new JsonObject();
        PacienteDao pacienteDao = new PacienteDao();

        try {
            String dniPaciente = jsonObject.get("DNI").getAsString();
            boolean pacEliminado = pacienteDao.eliminarPaciente(dniPaciente, sesionUsuario.getId());
            json.addProperty("estado", pacEliminado);
            json.addProperty("mensaje", pacEliminado
                    ? "Paciente eliminado correctamente."
                    : "No se encontró el paciente.");
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error al eliminar paciente.", e);
            json.addProperty("estado", false);
            json.addProperty("mensaje", "No se pudo eliminar el paciente.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(json.toString());
    }

    private void regPaciente(JsonObject datosJson, Usuario sesionUsuario, HttpServletResponse response)
            throws IOException {

        PacienteDao pacienteReg = new PacienteDao();
        JsonObject jsonResponse = new JsonObject();
        int idUsuario = sesionUsuario.getId();

        try {
            String parentesco = datosJson.get("parentesco").getAsString();
            String dni = datosJson.get("dni").getAsString();
            String sexo = datosJson.get("sexo").getAsString();
            String apellidoPat = datosJson.get("apellidoPat").getAsString();
            String apellidoMat = datosJson.get("apellidoMat").getAsString();
            String nombre = datosJson.get("nombre").getAsString();
            String fecha = datosJson.get("fecha").getAsString();
            String correo = datosJson.get("correo").getAsString();
            String telefono = datosJson.get("telefono").getAsString();
            String direccion = datosJson.get("direccion").getAsString();
            String consulta = datosJson.get("consulta").getAsString();

            if (pacienteReg.existePaciente(dni, idUsuario)) {
                jsonResponse.addProperty("estado", false);
                jsonResponse.addProperty("mensaje", "Ya existe un paciente con esos datos.");
            } else {
                Paciente paciente = new Paciente(0, parentesco, dni, sexo, apellidoPat, apellidoMat,
                        nombre, fecha, correo, telefono, direccion, consulta, idUsuario);
                pacienteReg.agregarPaciente(paciente);
                jsonResponse.addProperty("estado", true);
                jsonResponse.addProperty("mensaje", "Paciente registrado con éxito.");
            }
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error al registrar paciente.", e);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "No se pudo registrar el paciente.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        response.getWriter().write(jsonResponse.toString());
    }

    private Usuario usuarioDeSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return (Usuario) session.getAttribute("usuarioLogeado");
    }
}
