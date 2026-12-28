<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="models.Usuario" %>
<%
    Usuario usuario = (Usuario) session.getAttribute("usuarioLogeado");
    if (usuario != null) {
        if (usuario.isMedico()) {
            response.sendRedirect("AgendaMedica.jsp");
        } else {
            response.sendRedirect("GestionPacientes.jsp");
        }
    } else {
        response.sendRedirect("Login.jsp");
    }
%>
