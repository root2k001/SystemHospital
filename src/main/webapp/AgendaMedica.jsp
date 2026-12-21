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
    <title>Hospira Premium | Agenda Médica</title>
    <link rel="stylesheet" href="css/globals.css">
    <link rel="stylesheet" href="css/estilosGestionPac.css">
    <link rel="stylesheet" href="css/shared.css">
    <link rel="stylesheet" href="css/misCitas.css">
    <link rel="stylesheet" href="css/agendaMedica.css">
</head>
<body class="agenda-medica-body">
    <header class="agenda-header">
        <div>
            <p class="agenda-kicker">Hospira Premium</p>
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

    <script src="js/domSafe.js"></script>
    <script src="js/agendaMedica.js"></script>
</body>
</html>
