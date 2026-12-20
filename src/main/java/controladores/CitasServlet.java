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
import service.BusinessException;
import service.CatalogoService;
import service.CitaService;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Collections;
import java.util.Map;

@WebServlet("/CitasServlet")
public class CitasServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final CatalogoService catalogoService = new CatalogoService();
    private final CitaService citaService = new CitaService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();

        Usuario sesionUsuario = usuarioDeSesion(request);
        if (sesionUsuario == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print(JsonViews.toJson(Collections.singletonMap("error", "Sesión no activa.")));
            return;
        }

        String accion = request.getParameter("accion");
        if (accion == null) {
            accion = "";
        }

        try {
            switch (accion) {
                case "especialidades" -> out.print(JsonViews.toJson(catalogoService.listarEspecialidades()));
                case "doctores" -> out.print(JsonViews.toJson(
                        catalogoService.listarDoctoresPorEspecialidad(request.getParameter("especialidad"))));
                case "horarios" -> out.print(JsonViews.toJson(
                        catalogoService.listarHorariosPorDoctor(parsePositiveInt(request.getParameter("doctorId"), "doctorId"))));
                case "ocupados" -> out.print(JsonViews.toJson(citaService.listarHorasOcupadas(
                        parsePositiveInt(request.getParameter("doctorId"), "doctorId"),
                        request.getParameter("fecha"))));
                case "misCitas" -> out.print(JsonViews.toJson(citaService.listarPorUsuario(sesionUsuario.getId())));
                default -> {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    out.print(JsonViews.toJson(Collections.singletonMap("error", "Acción no reconocida.")));
                }
            }
        } catch (BusinessException e) {
            response.setStatus(e.getHttpStatus());
            out.print(JsonViews.toJson(Collections.singletonMap("error", e.getMessage())));
        } catch (NumberFormatException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print(JsonViews.toJson(Collections.singletonMap("error", "Parámetro numérico inválido.")));
        } catch (Exception e) {
            AppLog.error(CitasServlet.class, "Error interno al consultar citas.", e);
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
        PrintWriter out = response.getWriter();
        JsonObject jsonResponse = new JsonObject();

        Usuario sesionUsuario = usuarioDeSesion(request);
        if (sesionUsuario == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Sesión no activa. Por favor inicia sesión.");
            out.print(jsonResponse.toString());
            return;
        }

        try {
            JsonObject body = JsonParser.parseReader(request.getReader()).getAsJsonObject();
            String accion = body.has("accion") ? body.get("accion").getAsString() : "";

            if ("reservar".equals(accion)) {
                Map<String, Object> resultado = citaService.reservar(sesionUsuario, leerReserva(body));
                out.print(JsonViews.toJson(resultado));
            } else if ("cancelarCita".equals(accion)) {
                String codigo = body.has("codigo") ? body.get("codigo").getAsString() : "";
                if (citaService.cancelar(codigo, sesionUsuario.getId())) {
                    jsonResponse.addProperty("estado", true);
                    jsonResponse.addProperty("mensaje", "Cita cancelada exitosamente.");
                } else {
                    jsonResponse.addProperty("estado", false);
                    jsonResponse.addProperty("mensaje", "No se pudo cancelar la cita.");
                }
                out.print(jsonResponse.toString());
            } else {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                jsonResponse.addProperty("estado", false);
                jsonResponse.addProperty("mensaje", "Acción POST no reconocida.");
                out.print(jsonResponse.toString());
            }
        } catch (BusinessException e) {
            response.setStatus(e.getHttpStatus());
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
            out.print(jsonResponse.toString());
        } catch (Exception e) {
            AppLog.error(CitasServlet.class, "Error interno al procesar la reserva.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Error interno al procesar la reserva.");
            out.print(jsonResponse.toString());
        }

        out.flush();
    }

    private CitaService.ReservaRequest leerReserva(JsonObject body) {
        CitaService.ReservaRequest request = new CitaService.ReservaRequest();
        request.tipoReserva = body.has("tipoReserva") ? body.get("tipoReserva").getAsString() : "";
        request.doctorId = body.has("doctorId") ? body.get("doctorId").getAsInt() : 0;
        request.fecha = body.has("fecha") ? body.get("fecha").getAsString() : "";
        request.hora = body.has("hora") ? body.get("hora").getAsString() : "";
        request.motivo = body.has("motivo") ? body.get("motivo").getAsString() : "";
        request.metodoPago = body.has("metodoPago") ? body.get("metodoPago").getAsString() : "";
        request.pacienteId = body.has("pacienteId") ? body.get("pacienteId").getAsInt() : 0;
        return request;
    }

    private int parsePositiveInt(String raw, String nombre) throws BusinessException {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException(400, "Parámetro '" + nombre + "' requerido.");
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value <= 0) {
                throw new BusinessException(400, "Parámetro '" + nombre + "' inválido.");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new BusinessException(400, "Parámetro '" + nombre + "' inválido.");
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
