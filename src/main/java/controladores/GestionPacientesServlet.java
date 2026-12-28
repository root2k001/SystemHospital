package controladores;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import configuraciones.AppLog;
import configuraciones.JsonViews;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Paciente;
import models.Usuario;
import service.BusinessException;
import service.PacienteService;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Collections;

@WebServlet("/GestionPacientesServlet")
public class GestionPacientesServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final PacienteService pacienteService = new PacienteService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();

        Usuario sesionUsuario = usuarioDeSesion(request);
        if (sesionUsuario == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print(JsonViews.toJson(Collections.singletonMap("error", "Usuario no autenticado.")));
            return;
        }

        int idUsuario = sesionUsuario.getId();
        String accion = request.getParameter("accion");
        if (accion == null) {
            accion = "pacientes";
        }

        try {
            switch (accion) {
                case "stats" -> out.print(JsonViews.toJson(pacienteService.stats(idUsuario)));
                default -> out.print(JsonViews.toJson(pacienteService.listar(idUsuario)));
            }
            out.flush();
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error interno al consultar pacientes.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print(JsonViews.toJson(Collections.singletonMap("error", "Error interno al procesar la solicitud.")));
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
                case "registrar" -> registrar(jsonObject, sesionUsuario, response);
                case "eliminar" -> eliminar(jsonObject, sesionUsuario, response);
                case "editar" -> editar(jsonObject, sesionUsuario, response);
                default -> {
                    JsonObject err = new JsonObject();
                    err.addProperty("estado", false);
                    err.addProperty("mensaje", "Acción no reconocida");
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().write(err.toString());
                }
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

    private void editar(JsonObject jsonObject, Usuario sesionUsuario, HttpServletResponse response)
            throws IOException {
        JsonObject json = new JsonObject();
        try {
            Paciente paciente = new Paciente();
            paciente.setDni(required(jsonObject, "DNI"));
            paciente.setParentesco(required(jsonObject, "parentesco"));
            paciente.setCorreo(optional(jsonObject, "correo"));
            paciente.setFecha(optional(jsonObject, "fechaNac"));
            paciente.setTelefono(optional(jsonObject, "telefono"));
            paciente.setDireccion(optional(jsonObject, "direccion"));

            pacienteService.editar(paciente, sesionUsuario.getId());
            json.addProperty("estado", true);
            json.addProperty("mensaje", "Paciente actualizado exitosamente.");
        } catch (BusinessException e) {
            json.addProperty("estado", false);
            json.addProperty("mensaje", e.getMessage());
            response.setStatus(e.getHttpStatus());
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error al editar paciente.", e);
            json.addProperty("estado", false);
            json.addProperty("mensaje", "Error al procesar la edición del paciente.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(json.toString());
    }

    private void eliminar(JsonObject jsonObject, Usuario sesionUsuario, HttpServletResponse response)
            throws IOException {
        JsonObject json = new JsonObject();
        try {
            pacienteService.eliminar(required(jsonObject, "DNI"), sesionUsuario.getId(), sesionUsuario.getDni());
            json.addProperty("estado", true);
            json.addProperty("mensaje", "Paciente archivado. El historial de citas se conserva.");
        } catch (BusinessException e) {
            json.addProperty("estado", false);
            json.addProperty("mensaje", e.getMessage());
            response.setStatus(e.getHttpStatus());
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error al eliminar paciente.", e);
            json.addProperty("estado", false);
            json.addProperty("mensaje", "No se pudo eliminar el paciente.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(json.toString());
    }

    private void registrar(JsonObject datosJson, Usuario sesionUsuario, HttpServletResponse response)
            throws IOException {

        JsonObject jsonResponse = new JsonObject();
        try {
            Paciente paciente = new Paciente(
                    0,
                    required(datosJson, "parentesco"),
                    required(datosJson, "dni"),
                    required(datosJson, "sexo"),
                    required(datosJson, "apellidoPat"),
                    required(datosJson, "apellidoMat"),
                    required(datosJson, "nombre"),
                    required(datosJson, "fecha"),
                    required(datosJson, "correo"),
                    required(datosJson, "telefono"),
                    required(datosJson, "direccion"),
                    required(datosJson, "consulta"),
                    sesionUsuario.getId());
            pacienteService.registrar(paciente, sesionUsuario.getDni());
            jsonResponse.addProperty("estado", true);
            jsonResponse.addProperty("mensaje", "Paciente registrado con éxito.");
        } catch (BusinessException e) {
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
            response.setStatus(e.getHttpStatus());
        } catch (Exception e) {
            AppLog.error(GestionPacientesServlet.class, "Error al registrar paciente.", e);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "No se pudo registrar el paciente.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        response.getWriter().write(jsonResponse.toString());
    }

    private String required(JsonObject json, String key) throws BusinessException {
        if (!json.has(key) || json.get(key).isJsonNull()) {
            throw new BusinessException(400, "Faltan datos obligatorios del paciente.");
        }
        String value = json.get(key).getAsString();
        if (value == null || value.isBlank()) {
            throw new BusinessException(400, "Faltan datos obligatorios del paciente.");
        }
        return value.trim();
    }

    private String optional(JsonObject json, String key) {
        if (!json.has(key) || json.get(key).isJsonNull()) {
            return "";
        }
        return json.get(key).getAsString();
    }

    private Usuario usuarioDeSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return (Usuario) session.getAttribute("usuarioLogeado");
    }
}
