package controladores;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import configuraciones.AppLog;
import dao.ConsultaDao;
import dao.DoctorDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Consulta;
import models.Usuario;

import java.io.IOException;
import java.io.PrintWriter;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@WebServlet("/CitasServlet")
public class CitasServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] CODIGO_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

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
            out.print(gson.toJson(Collections.singletonMap("error", "Sesión no activa.")));
            return;
        }

        String accion = request.getParameter("accion");
        if (accion == null) {
            accion = "";
        }

        try {
            switch (accion) {
                case "especialidades": {
                    List<String> lista = DoctorDao.listarEspecialidades();
                    out.print(gson.toJson(lista));
                    break;
                }
                case "doctores": {
                    String especialidad = request.getParameter("especialidad");
                    if (especialidad == null || especialidad.trim().isEmpty()) {
                        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                        out.print(gson.toJson(Collections.singletonMap("error", "Parámetro 'especialidad' requerido.")));
                        return;
                    }
                    List<Map<String, Object>> doctores = DoctorDao.listarDoctoresPorEspecialidad(especialidad);
                    out.print(gson.toJson(doctores));
                    break;
                }
                case "horarios": {
                    String doctorIdStr = request.getParameter("doctorId");
                    if (doctorIdStr == null || doctorIdStr.trim().isEmpty()) {
                        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                        out.print(gson.toJson(Collections.singletonMap("error", "Parámetro 'doctorId' requerido.")));
                        return;
                    }
                    int doctorId = Integer.parseInt(doctorIdStr);
                    Map<String, List<String>> horarios = DoctorDao.listarHorariosPorDoctor(doctorId);
                    out.print(gson.toJson(horarios));
                    break;
                }
                case "misCitas": {
                    List<Map<String, Object>> citas = ConsultaDao.listarPorUsuario(sesionUsuario.getId());
                    out.print(gson.toJson(citas));
                    break;
                }
                default: {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    out.print(gson.toJson(Collections.singletonMap("error", "Acción no reconocida.")));
                }
            }
        } catch (Exception e) {
            AppLog.error(CitasServlet.class, "Error interno al consultar citas.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print(gson.toJson(Collections.singletonMap("error", "Error interno al procesar la solicitud.")));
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
                registrarCita(body, sesionUsuario, response, out);
            } else if ("cancelarCita".equals(accion)) {
                String codigo = body.has("codigo") ? body.get("codigo").getAsString() : "";
                if (!codigo.isEmpty() && ConsultaDao.cancelarCita(codigo, sesionUsuario.getId())) {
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
        } catch (Exception e) {
            AppLog.error(CitasServlet.class, "Error interno al procesar la reserva.", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Error interno al procesar la reserva.");
            out.print(jsonResponse.toString());
        }

        out.flush();
    }

    private void registrarCita(JsonObject body, Usuario usuario,
                               HttpServletResponse response, PrintWriter out) throws Exception {

        JsonObject jsonResponse = new JsonObject();

        String tipoReserva = body.has("tipoReserva") ? body.get("tipoReserva").getAsString() : "titular";
        int doctorId = body.has("doctorId") ? body.get("doctorId").getAsInt() : 0;
        String fecha = body.has("fecha") ? body.get("fecha").getAsString() : "";
        String hora = body.has("hora") ? body.get("hora").getAsString() : "";
        String motivo = body.has("motivo") ? body.get("motivo").getAsString() : "Consulta médica";
        String metodoPago = body.has("metodoPago") ? body.get("metodoPago").getAsString() : "presencial";
        String codigoReserva = generarCodigo();

        if (doctorId == 0 || fecha.isEmpty() || hora.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "Faltan datos obligatorios: doctorId, fecha, hora.");
            out.print(jsonResponse.toString());
            return;
        }

        boolean ocupado = DoctorDao.estaOcupado(doctorId, fecha, hora);
        if (ocupado) {
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "El horario seleccionado ya no está disponible. Por favor elige otro.");
            out.print(jsonResponse.toString());
            return;
        }

        int pacienteId;
        if ("titular".equals(tipoReserva)) {
            pacienteId = ConsultaDao.obtenerOCrearPacienteTitular(usuario);
            if (pacienteId < 0) {
                jsonResponse.addProperty("estado", false);
                jsonResponse.addProperty("mensaje", "No se pudo identificar el paciente titular.");
                out.print(jsonResponse.toString());
                return;
            }
        } else {
            if (!body.has("pacienteId") || body.get("pacienteId").getAsInt() == 0) {
                jsonResponse.addProperty("estado", false);
                jsonResponse.addProperty("mensaje", "Se debe seleccionar un familiar/conocido registrado.");
                out.print(jsonResponse.toString());
                return;
            }
            pacienteId = body.get("pacienteId").getAsInt();
            if (!ConsultaDao.pacientePerteneceAUsuario(pacienteId, usuario.getId())) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                jsonResponse.addProperty("estado", false);
                jsonResponse.addProperty("mensaje", "El paciente seleccionado no pertenece a tu cuenta.");
                out.print(jsonResponse.toString());
                return;
            }
        }

        Consulta consulta = new Consulta(pacienteId, doctorId, fecha, hora,
                motivo, codigoReserva, metodoPago,
                "Reservada", tipoReserva);

        int idGenerado;
        try {
            idGenerado = insertarConCodigoUnico(consulta);
        } catch (SQLException e) {
            if (esViolacionUnicidad(e)) {
                jsonResponse.addProperty("estado", false);
                jsonResponse.addProperty("mensaje", "El horario seleccionado ya no está disponible. Por favor elige otro.");
                out.print(jsonResponse.toString());
                return;
            }
            throw e;
        }

        if (idGenerado > 0) {
            jsonResponse.addProperty("estado", true);
            jsonResponse.addProperty("mensaje", "Cita registrada exitosamente.");
            jsonResponse.addProperty("codigoReserva", consulta.getCodigoReserva());
            jsonResponse.addProperty("citaId", idGenerado);
        } else {
            jsonResponse.addProperty("estado", false);
            jsonResponse.addProperty("mensaje", "No se pudo registrar la cita. Intenta de nuevo.");
        }

        out.print(jsonResponse.toString());
    }

    private int insertarConCodigoUnico(Consulta consulta) throws SQLException {
        SQLException lastUnique = null;
        for (int intento = 0; intento < 5; intento++) {
            try {
                return ConsultaDao.registrarCita(consulta);
            } catch (SQLException e) {
                if (esViolacionUnicidad(e) && esCodigoDuplicado(e)) {
                    lastUnique = e;
                    consulta.setCodigoReserva(generarCodigo());
                    continue;
                }
                throw e;
            }
        }
        throw lastUnique != null ? lastUnique : new SQLException("No se pudo generar un código de reserva único.");
    }

    private boolean esViolacionUnicidad(SQLException e) {
        int code = e.getErrorCode();
        return code == 2601 || code == 2627;
    }

    private boolean esCodigoDuplicado(SQLException e) {
        String message = e.getMessage();
        return message != null && message.contains("UQ_Consultas_codigo_reserva");
    }

    private String generarCodigo() {
        StringBuilder sb = new StringBuilder("HP-");
        for (int i = 0; i < 8; i++) {
            sb.append(CODIGO_CHARS[RANDOM.nextInt(CODIGO_CHARS.length)]);
        }
        return sb.toString();
    }

    private Usuario usuarioDeSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        return (Usuario) session.getAttribute("usuarioLogeado");
    }
}
