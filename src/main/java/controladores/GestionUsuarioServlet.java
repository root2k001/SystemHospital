package controladores;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import configuraciones.AppLog;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Usuario;
import service.BusinessException;
import service.UsuarioService;

import java.io.IOException;

@WebServlet("/GestionUsuarioServlet")
public class GestionUsuarioServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final UsuarioService usuarioService;

    public GestionUsuarioServlet() {
        this(new UsuarioService());
    }

    GestionUsuarioServlet(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect(request.getContextPath() + "/GestionPacientes.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            JsonObject jsonObject = JsonParser.parseReader(request.getReader()).getAsJsonObject();
            String accion = jsonObject.get("accion").getAsString();

            switch (accion) {
                case "actualizarDatos" -> actualizarDatos(jsonObject, request, response);
                case "actualizarDatosClinicos" -> actualizarDatosClinicos(jsonObject, request, response);
                case "cerrarSesion" -> cerrarSesion(request, response);
                case "actualizarFoto" -> actualizarFoto(jsonObject, request, response);
                default -> {
                    JsonObject err = new JsonObject();
                    err.addProperty("status", false);
                    err.addProperty("mensaje", "Acción no reconocida");
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write(err.toString());
                }
            }
        } catch (Exception e) {
            AppLog.error(GestionUsuarioServlet.class, "Error interno gestionando usuario.", e);
            JsonObject jsonResponse = new JsonObject();
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Error interno en el servidor gestionando usuario");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(jsonResponse.toString());
        }
    }

    private void cerrarSesion(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        JsonObject jsonResponse = new JsonObject();
        jsonResponse.addProperty("status", true);
        jsonResponse.addProperty("mensaje", "Sesión cerrada correctamente");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(jsonResponse.toString());
    }

    private void actualizarDatos(JsonObject jsonObject, HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        JsonObject jsonResponse = new JsonObject();
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        Usuario usuario = session == null ? null : (Usuario) session.getAttribute("usuarioLogeado");
        if (usuario == null) {
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "La sesión expiró. Vuelve a iniciar sesión.");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(jsonResponse.toString());
            return;
        }

        try {
            String correo = jsonObject.get("correo").getAsString();
            boolean pesoPresente = campoPresente(jsonObject, "peso");
            boolean alturaPresente = campoPresente(jsonObject, "altura");
            boolean sangrePresente = campoPresente(jsonObject, "tipoSangre");
            String peso = pesoPresente ? valorCampo(jsonObject, "peso") : null;
            String altura = alturaPresente ? valorCampo(jsonObject, "altura") : null;
            String tipoSangre = sangrePresente ? valorCampo(jsonObject, "tipoSangre") : null;

            Usuario fresco = usuarioService.actualizarPerfilParcial(
                    usuario.getId(), correo,
                    pesoPresente, peso,
                    alturaPresente, altura,
                    sangrePresente, tipoSangre);
            copiarPerfilEnSesion(session, usuario, fresco);

            jsonResponse.addProperty("status", true);
            jsonResponse.addProperty("mensaje", "Datos actualizados, por favor inicie sesion nuevamente si cambio su correo.");
            jsonResponse.addProperty("peso", nuloAVacio(fresco.getPeso()));
            jsonResponse.addProperty("altura", nuloAVacio(fresco.getAltura()));
            jsonResponse.addProperty("tipoDeSangre", nuloAVacio(fresco.getTipoDeSangre()));
            jsonResponse.addProperty("correo", fresco.getCorreo() == null ? "" : fresco.getCorreo());
        } catch (BusinessException e) {
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
            response.setStatus(e.getHttpStatus());
        } catch (Exception e) {
            AppLog.error(GestionUsuarioServlet.class, "Error al actualizar perfil.", e);
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Error al procesar los datos enviados.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(jsonResponse.toString());
    }

    private void actualizarDatosClinicos(JsonObject jsonObject, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        JsonObject jsonResponse = new JsonObject();
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        Usuario usuario = session == null ? null : (Usuario) session.getAttribute("usuarioLogeado");
        if (usuario == null) {
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "La sesión expiró. Vuelve a iniciar sesión.");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(jsonResponse.toString());
            return;
        }
        if (usuario.isMedico()) {
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Esta acción es solo para titulares de cuenta.");
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write(jsonResponse.toString());
            return;
        }

        try {
            String peso = jsonObject.has("peso") ? jsonObject.get("peso").getAsString() : "";
            String altura = jsonObject.has("altura") ? jsonObject.get("altura").getAsString() : "";
            String tipoSangre = jsonObject.has("tipoSangre") ? jsonObject.get("tipoSangre").getAsString() : "";

            UsuarioService.DatosClinicos guardados = usuarioService.actualizarDatosClinicosOpcionales(
                    usuario.getId(), peso, altura, tipoSangre);
            Usuario fresco = usuarioService.obtenerPorId(usuario.getId());
            if (fresco != null) {
                copiarPerfilEnSesion(session, usuario, fresco);
            } else {
                usuario.setPeso(guardados.peso());
                usuario.setAltura(guardados.altura());
                usuario.setTipoDeSangre(guardados.tipoSangre());
                session.setAttribute("usuarioLogeado", usuario);
            }

            jsonResponse.addProperty("status", true);
            jsonResponse.addProperty("mensaje", "Datos clínicos actualizados.");
            jsonResponse.addProperty("peso", guardados.peso());
            jsonResponse.addProperty("altura", guardados.altura());
            jsonResponse.addProperty("tipoDeSangre", guardados.tipoSangre());
        } catch (BusinessException e) {
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
            response.setStatus(e.getHttpStatus());
        } catch (Exception e) {
            AppLog.error(GestionUsuarioServlet.class, "Error al actualizar datos clínicos.", e);
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Error al procesar los datos clínicos.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(jsonResponse.toString());
    }

    private void actualizarFoto(JsonObject jsonObject, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        JsonObject jsonResponse = new JsonObject();
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogeado") : null;
        if (usuario == null) {
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Sesión no activa.");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(jsonResponse.toString());
            return;
        }
        try {
            String fotoBase64 = jsonObject.get("foto").getAsString();
            String guardada = usuarioService.actualizarFoto(usuario.getId(), fotoBase64);
            usuario.setFotoPerfil(guardada);
            session.setAttribute("usuarioLogeado", usuario);
            jsonResponse.addProperty("status", true);
            jsonResponse.addProperty("foto", guardada);
            jsonResponse.addProperty("mensaje", "Foto actualizada correctamente.");
        } catch (BusinessException e) {
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
            response.setStatus(e.getHttpStatus());
        } catch (Exception e) {
            AppLog.error(GestionUsuarioServlet.class, "Error al actualizar foto de perfil.", e);
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Error al procesar la foto.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(jsonResponse.toString());
    }

    private static boolean campoPresente(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull();
    }

    private static String valorCampo(JsonObject json, String key) {
        String value = json.get(key).getAsString();
        return value == null ? "" : value;
    }

    private static void copiarPerfilEnSesion(HttpSession session, Usuario sesion, Usuario fresco) {
        sesion.setCorreo(fresco.getCorreo());
        sesion.setPeso(fresco.getPeso());
        sesion.setAltura(fresco.getAltura());
        sesion.setTipoDeSangre(fresco.getTipoDeSangre());
        session.setAttribute("usuarioLogeado", sesion);
    }

    private static String nuloAVacio(String value) {
        return value == null ? "" : value;
    }
}
