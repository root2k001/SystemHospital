<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%
    if (session.getAttribute("usuarioLogeado") != null) {
        response.sendRedirect("GestionPacientes.jsp");
    } else {
        response.sendRedirect("Login.jsp");
    }
%>
