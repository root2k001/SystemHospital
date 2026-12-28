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
import models.Usuario;
import service.AgendaMedicaService;
import service.BusinessException;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Collections;

@WebServlet("/AgendaMedicaServlet")
public class AgendaMedicaServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final AgendaMedicaService agendaMedicaService = new AgendaMedicaService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();

        Usuario usuario = usuarioDeSesion(request);
        if (usuario == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print(JsonViews.toJson(Collections.singletonMap("error", "Sesión no activa.")));
            return;
        }

        try {
            int doctorId = doctorIdDe(usuario);
            String accion = request.getParameter("accion");
            if ("datosClinicos".equals(accion)) {
                int consultaId = parsePositiveInt(request.getParameter("consultaId"));
                out.print(JsonViews.toJson(agendaMedicaService.obtenerDatosClinicos(consultaId, doctorId)));
            } else {
                out.print(JsonViews.toJson(agendaMedicaService.listar(doctorId)));
            }
        } catch (BusinessException e) {
            response.setStatus(e.getHttpStatus());
            out.print(JsonViews.toJson(Collections.singletonMap("error", e.getMessage())));
        } catch (Exception e) {
            AppLog.error(AgendaMedicaServlet.class, "Error al consultar la agenda médica.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print(JsonViews.toJson(Collections.singletonMap("error", "Error interno al procesar la solicitud.")));
        }
        out.flush();
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        JsonObject jsonResponse = new JsonObject();

        Usuario usuario = usuarioDeSesion(request);
        if (usuario == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Sesión no activa.");
            response.getWriter().write(jsonResponse.toString());
            return;
        }

        try {
            JsonObject body = JsonParser.parseReader(request.getReader()).getAsJsonObject();
            String accion = body.has("accion") ? body.get("accion").getAsString() : "";
            int consultaId = body.has("consultaId") ? body.get("consultaId").getAsInt() : 0;
            if ("completar".equals(accion)) {
                agendaMedicaService.completar(consultaId, doctorIdDe(usuario));
                jsonResponse.addProperty("estado", true);
                jsonResponse.addProperty("mensaje", "Cita marcada como completada.");
            } else if ("actualizarDatosClinicos".equals(accion)) {
                String peso = body.has("peso") ? body.get("peso").getAsString() : "";
                String altura = body.has("altura") ? body.get("altura").getAsString() : "";
                String tipoSangre = body.has("tipoSangre") ? body.get("tipoSangre").getAsString() : "";
                jsonResponse.add("datos", JsonViews.gson().toJsonTree(
                        agendaMedicaService.actualizarDatosClinicos(
                                consultaId, doctorIdDe(usuario), peso, altura, tipoSangre)));
                jsonResponse.addProperty("estado", true);
                jsonResponse.addProperty("mensaje", "Datos clínicos actualizados.");
            } else {
                throw new BusinessException(400, "Acción no reconocida.");
            }
        } catch (BusinessException e) {
            response.setStatus(e.getHttpStatus());
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
        } catch (Exception e) {
            AppLog.error(AgendaMedicaServlet.class, "Error al completar la cita.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Error interno al completar la cita.");
        }
        response.getWriter().write(jsonResponse.toString());
    }

    private int doctorIdDe(Usuario usuario) throws BusinessException {
        if (!usuario.isMedico() || usuario.getDoctorId() == null || usuario.getDoctorId() <= 0) {
            throw new BusinessException(403, "La cuenta médica no está vinculada a un doctor.");
        }
        return usuario.getDoctorId();
    }

    private int parsePositiveInt(String raw) throws BusinessException {
        try {
            int value = Integer.parseInt(raw == null ? "" : raw.trim());
            if (value <= 0) {
                throw new BusinessException(400, "El identificador de la cita es obligatorio.");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new BusinessException(400, "El identificador de la cita es obligatorio.");
        }
    }

    private Usuario usuarioDeSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return (Usuario) session.getAttribute("usuarioLogeado");
    }
}
