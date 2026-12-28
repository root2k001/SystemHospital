<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="models.Usuario" %>
<%@ page import="configuraciones.HtmlEscape" %>
<%
    Usuario usuario = (Usuario) session.getAttribute("usuarioLogeado");
    if (usuario == null) {
        response.sendRedirect("Login.jsp");
        return;
    }
    if (!usuario.isMedico()) {
        response.sendRedirect("GestionPacientes.jsp");
        return;
    }
%>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>LuMed | Agenda Médica</title>
    <link rel="stylesheet" href="css/globals.css">
    <link rel="stylesheet" href="css/estilosGestionPac.css">
    <link rel="stylesheet" href="css/shared.css">
    <link rel="stylesheet" href="css/misCitas.css">
    <link rel="stylesheet" href="css/agendaMedica.css">
</head>
<body class="agenda-medica-body">
    <header class="agenda-header">
        <div>
            <p class="agenda-kicker">LuMed</p>
            <h1>Agenda médica</h1>
            <p>Dr. <%= HtmlEscape.html(usuario.getNombre()) %> <%= HtmlEscape.html(usuario.getApellido()) %></p>
        </div>
        <button type="button" class="btn-primary-action" id="btn-cerrar-sesion">Cerrar sesión</button>
    </header>

    <main class="agenda-main">
        <div class="citas-table-wrap">
            <div class="citas-loading" id="agenda-loading">Cargando citas...</div>
            <table class="citas-table" id="agenda-table" style="display:none">
                <thead>
                    <tr>
                        <th>Fecha</th>
                        <th>Hora</th>
                        <th>Paciente</th>
                        <th>Motivo de consulta</th>
                        <th>Estado</th>
                        <th>Acción</th>
                    </tr>
                </thead>
                <tbody id="agenda-tbody"></tbody>
            </table>
            <div class="citas-empty" id="agenda-empty" style="display:none">
                <p>No hay citas en tu agenda.</p>
                <span>Cuando un titular reserve contigo, aparecerá aquí.</span>
            </div>
        </div>
        <p class="agenda-feedback" id="agenda-feedback" hidden></p>
    </main>

    <div class="clinical-modal-overlay" id="clinical-modal-overlay" hidden>
        <div class="clinical-modal" role="dialog" aria-labelledby="clinical-modal-title">
            <h2 id="clinical-modal-title">Datos clínicos</h2>
            <p id="clinical-modal-patient"></p>
            <form id="clinical-form">
                <input type="hidden" id="clinical-consulta-id">
                <label>Peso (kg)
                    <input type="text" id="clinical-peso" inputmode="decimal">
                </label>
                <label>Altura / talla (m)
                    <input type="text" id="clinical-altura" inputmode="decimal">
                </label>
                <label>Tipo de sangre
                    <select id="clinical-sangre">
                        <option value="">Seleccione</option>
                        <option value="A+">A+</option>
                        <option value="A-">A-</option>
                        <option value="B+">B+</option>
                        <option value="B-">B-</option>
                        <option value="AB+">AB+</option>
                        <option value="AB-">AB-</option>
                        <option value="O+">O+</option>
                        <option value="O-">O-</option>
                    </select>
                </label>
                <div class="clinical-modal-actions">
                    <button type="button" class="btn-secondary-action" id="clinical-cancel">Cancelar</button>
                    <button type="submit" class="btn-primary-action">Guardar</button>
                </div>
            </form>
        </div>
    </div>

    <script src="js/domSafe.js"></script>
    <script src="js/agendaMedica.js"></script>
</body>
</html>
