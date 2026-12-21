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
import service.ResenaService;

import java.io.IOException;
import java.util.Map;

@WebServlet("/ResenasServlet")
public class ResenasServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final ResenaService resenaService = new ResenaService();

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
            int consultaId = body.has("consultaId") ? body.get("consultaId").getAsInt() : 0;
            Integer puntuacion = leerPuntuacion(body);
            String comentario = body.has("comentario") && !body.get("comentario").isJsonNull()
                    ? body.get("comentario").getAsString()
                    : "";
            Map<String, Object> resultado = resenaService.registrar(usuario, consultaId, puntuacion, comentario);
            response.getWriter().write(JsonViews.toJson(resultado));
        } catch (BusinessException e) {
            response.setStatus(e.getHttpStatus());
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
            response.getWriter().write(jsonResponse.toString());
        } catch (Exception e) {
            AppLog.error(ResenasServlet.class, "Error al registrar la reseña.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Error interno al registrar la calificación.");
            response.getWriter().write(jsonResponse.toString());
        }
    }

    private Integer leerPuntuacion(JsonObject body) throws BusinessException {
        if (!body.has("puntuacion") || body.get("puntuacion").isJsonNull()) {
            throw new BusinessException(400, "La puntuación es obligatoria.");
        }
        try {
            if (body.get("puntuacion").getAsJsonPrimitive().isNumber()) {
                double raw = body.get("puntuacion").getAsDouble();
                if (raw != Math.rint(raw)) {
                    throw new BusinessException(400, "La puntuación debe ser un número entero entre 1 y 5.");
                }
                return (int) raw;
            }
            return Integer.parseInt(body.get("puntuacion").getAsString().trim());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(400, "La puntuación debe ser un número entero entre 1 y 5.");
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
