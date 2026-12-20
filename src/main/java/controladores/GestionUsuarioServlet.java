package controladores;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import configuraciones.AppLog;
import dao.UsuariosDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Usuario;

import java.io.IOException;

@WebServlet("/GestionUsuarioServlet")
public class GestionUsuarioServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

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
                case "actualizarDatos":
                    actualizarDatos(jsonObject, request, response);
                    break;
                case "cerrarSesion":
                    cerrarSesion(request, response);
                    break;
                case "actualizarFoto":
                    actualizarFoto(jsonObject, request, response);
                    break;
                default:
                    JsonObject err = new JsonObject();
                    err.addProperty("status", false);
                    err.addProperty("mensaje", "Acción no reconocida");
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write(err.toString());
                    break;
            }
        } catch (Exception e) {
            AppLog.error(GestionUsuarioServlet.class, "Error interno gestionando usuario.", e);
            JsonObject jsonResponse = new JsonObject();
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Error interno en el servidor gestionando usuario");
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
            String altura = jsonObject.get("altura").getAsString();
            String peso = jsonObject.get("peso").getAsString();
            String tipoSangre = jsonObject.get("tipoSangre").getAsString();

            if (UsuariosDao.existeOtroUsuarioConCorreo(usuario.getId(), correo)) {
                jsonResponse.addProperty("status", false);
                jsonResponse.addProperty("mensaje", "Ya existe otro usuario utilizando ese correo.");
                response.getWriter().write(jsonResponse.toString());
                return;
            }

            boolean datosActualizados = UsuariosDao.actualizarPerfil(usuario.getId(), altura, peso, tipoSangre, correo);

            if (datosActualizados) {
                usuario.setCorreo(correo);
                usuario.setAltura(altura);
                usuario.setPeso(peso);
                usuario.setTipoDeSangre(tipoSangre);
                session.setAttribute("usuarioLogeado", usuario);

                jsonResponse.addProperty("status", true);
                jsonResponse.addProperty("mensaje", "Datos actualizados, por favor inicie sesion nuevamente si cambio su correo.");
            } else {
                jsonResponse.addProperty("status", false);
                jsonResponse.addProperty("mensaje", "No se actualizaron los datos.");
            }
        } catch (Exception e) {
            AppLog.error(GestionUsuarioServlet.class, "Error al actualizar perfil.", e);
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Error al procesar los datos enviados.");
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
            boolean ok = UsuariosDao.actualizarFoto(usuario.getId(), fotoBase64);
            if (ok) {
                usuario.setFotoPerfil(fotoBase64);
                session.setAttribute("usuarioLogeado", usuario);
                jsonResponse.addProperty("status", true);
                jsonResponse.addProperty("foto", fotoBase64);
                jsonResponse.addProperty("mensaje", "Foto actualizada correctamente.");
            } else {
                jsonResponse.addProperty("status", false);
                jsonResponse.addProperty("mensaje", "No se pudo guardar la foto.");
            }
        } catch (Exception e) {
            AppLog.error(GestionUsuarioServlet.class, "Error al actualizar foto de perfil.", e);
            jsonResponse.addProperty("status", false);
            jsonResponse.addProperty("mensaje", "Error al procesar la foto.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        response.getWriter().write(jsonResponse.toString());
    }
}
