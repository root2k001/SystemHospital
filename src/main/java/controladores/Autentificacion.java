package controladores;

import com.google.gson.Gson;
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
import service.BusinessException;
import service.UsuarioService;

import java.io.IOException;

@WebServlet("/Autentificacion")
public class Autentificacion extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final UsuarioService usuarioService = new UsuarioService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect(request.getContextPath() + "/Login.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {
            JsonObject datosJsonRecuperados = JsonParser.parseReader(request.getReader()).getAsJsonObject();
            String accion = datosJsonRecuperados.get("accion").getAsString();

            switch (accion) {
                case "login":
                    autentificacionLog(datosJsonRecuperados, request, response);
                    break;
                case "registrar":
                    registrarCliente(datosJsonRecuperados, request, response);
                    break;
                default:
                    JsonObject err = new JsonObject();
                    err.addProperty("estado", false);
                    err.addProperty("mensaje", "Acción no reconocida.");
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().write(err.toString());
            }
        } catch (Exception e) {
            AppLog.error(Autentificacion.class, "Error al procesar autenticación.", e);
            JsonObject err = new JsonObject();
            err.addProperty("estado", false);
            err.addProperty("status", "error");
            err.addProperty("mensaje", "No se pudo procesar la solicitud.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(err.toString());
        }
    }

    private void registrarCliente(JsonObject datosJson, HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        JsonObject jsonResponse = new JsonObject();

        String dni;
        String sexo;
        String fechNac;
        String correo;
        String nombre;
        String apellido;
        String contrasena;

        try {
            dni = optional(datosJson, "dni");
            correo = optional(datosJson, "correo");
            sexo = optional(datosJson, "genero");
            nombre = optional(datosJson, "nombre");
            apellido = optional(datosJson, "apellido");
            contrasena = optional(datosJson, "contrasena");
            fechNac = optional(datosJson, "fechaNac");
        } catch (Exception e) {
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Error al procesar los datos JSON.");
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(jsonResponse.toString());
            return;
        }

        Usuario usuarioReg = new Usuario(dni, nombre, apellido, correo, fechNac, sexo, contrasena);
        try {
            usuarioService.registrar(usuarioReg);
            jsonResponse.addProperty("estado", true);
            jsonResponse.addProperty("mensaje", "Usuario registrado correctamente.");
        } catch (BusinessException e) {
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", e.getMessage());
            response.setStatus(e.getHttpStatus());
        } catch (Exception e) {
            AppLog.error(Autentificacion.class, "Error al registrar usuario.", e);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "No se pudo registrar el usuario.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        response.getWriter().write(jsonResponse.toString());
    }

    private void autentificacionLog(JsonObject jsonObject, HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        Gson gson = new Gson();
        JsonObject datos = new JsonObject();

        try {
            String correo = jsonObject.get("correo").getAsString();
            String contrasena = jsonObject.get("contrasena").getAsString();

            Usuario usuario = new UsuariosDao().autenticar(correo, contrasena);

            if (usuario != null) {
                HttpSession oldSession = request.getSession(false);
                if (oldSession != null) {
                    oldSession.invalidate();
                }
                HttpSession session = request.getSession(true);
                session.setAttribute("usuarioLogeado", usuario);

                datos.addProperty("status", "success");
                datos.addProperty("mensaje", "validacion Correcta");
                datos.addProperty("rol", usuario.getRol());
                datos.addProperty("redirect", usuario.isMedico() ? "AgendaMedica.jsp" : "GestionPacientes.jsp");
            } else {
                datos.addProperty("status", "errorVALIDACION");
                datos.addProperty("mensaje", "Credenciales Incorrectas");
            }
        } catch (Exception e) {
            AppLog.error(Autentificacion.class, "Error al autenticar usuario.", e);
            datos.addProperty("status", "error");
            datos.addProperty("mensaje", "No se pudo procesar la solicitud.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        response.getWriter().write(gson.toJson(datos));
    }

    private static String optional(JsonObject json, String key) {
        if (!json.has(key) || json.get(key).isJsonNull()) {
            return "";
        }
        return json.get(key).getAsString();
    }
}
