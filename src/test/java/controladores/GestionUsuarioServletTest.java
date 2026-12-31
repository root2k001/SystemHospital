package controladores;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import service.UsuarioService;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestionUsuarioServletTest {

    @Mock
    private UsuarioService usuarioService;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;
    @Mock
    private HttpSession session;

    private GestionUsuarioServlet servlet;
    private StringWriter body;
    private Usuario sesion;

    @BeforeEach
    void setUp() throws Exception {
        servlet = new GestionUsuarioServlet(usuarioService);
        body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        sesion = new Usuario();
        sesion.setId(7);
        sesion.setCorreo("ana.lopez@exampleclinic.test");
        sesion.setPeso(null);
        sesion.setAltura(null);
        sesion.setTipoDeSangre(null);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("usuarioLogeado")).thenReturn(sesion);
    }

    @Test
    void datosClinicosEnBlancoNoReescribenValoresGuardadosPorElMedico() throws Exception {
        when(request.getReader()).thenReturn(new BufferedReader(new StringReader(
                "{\"accion\":\"actualizarDatosClinicos\",\"peso\":\"\",\"altura\":\"1.75\",\"tipoSangre\":\"\"}")));
        UsuarioService.DatosClinicos guardados = new UsuarioService.DatosClinicos("70", "1.75", "O+");
        when(usuarioService.actualizarDatosClinicosOpcionales(7, "", "1.75", "")).thenReturn(guardados);
        Usuario fresco = usuarioFresco("70", "1.75", "O+");
        when(usuarioService.obtenerPorId(7)).thenReturn(fresco);

        servlet.doPost(request, response);

        verify(usuarioService).actualizarDatosClinicosOpcionales(7, "", "1.75", "");
        verify(usuarioService, never()).actualizarDatosClinicos(anyInt(), any(), any(), any());
        assertEquals("70", sesion.getPeso());
        assertEquals("1.75", sesion.getAltura());
        assertEquals("O+", sesion.getTipoDeSangre());
        assertTrue(body.toString().contains("\"peso\":\"70\""));
        assertTrue(body.toString().contains("\"tipoDeSangre\":\"O+\""));
    }

    @Test
    void perfilSoloCambiaCorreoYConservaClinicosConcurrentes() throws Exception {
        when(request.getReader()).thenReturn(new BufferedReader(new StringReader(
                "{\"accion\":\"actualizarDatos\",\"correo\":\"ana.nueva@exampleclinic.test\"}")));
        Usuario fresco = usuarioFresco("71", "1.70", "A+");
        fresco.setCorreo("ana.nueva@exampleclinic.test");
        when(usuarioService.actualizarPerfilParcial(
                eq(7), eq("ana.nueva@exampleclinic.test"),
                eq(false), isNull(),
                eq(false), isNull(),
                eq(false), isNull())).thenReturn(fresco);

        servlet.doPost(request, response);

        verify(usuarioService).actualizarPerfilParcial(
                eq(7), eq("ana.nueva@exampleclinic.test"),
                eq(false), isNull(),
                eq(false), isNull(),
                eq(false), isNull());
        verify(usuarioService, never()).actualizarDatos(anyInt(), anyString(), any(), any(), any());
        assertEquals("71", sesion.getPeso());
        assertEquals("A+", sesion.getTipoDeSangre());
        assertEquals("ana.nueva@exampleclinic.test", sesion.getCorreo());
    }

    @Test
    void perfilPuedeBorrarUnValorClinicoDeFormaDeliberada() throws Exception {
        sesion.setPeso("70");
        sesion.setAltura("1.70");
        sesion.setTipoDeSangre("O+");
        when(request.getReader()).thenReturn(new BufferedReader(new StringReader(
                "{\"accion\":\"actualizarDatos\",\"correo\":\"ana.lopez@exampleclinic.test\",\"peso\":\"\"}")));
        Usuario fresco = usuarioFresco("", "1.70", "O+");
        when(usuarioService.actualizarPerfilParcial(
                eq(7), eq("ana.lopez@exampleclinic.test"),
                eq(true), eq(""),
                eq(false), isNull(),
                eq(false), isNull())).thenReturn(fresco);

        servlet.doPost(request, response);

        verify(usuarioService).actualizarPerfilParcial(
                eq(7), eq("ana.lopez@exampleclinic.test"),
                eq(true), eq(""),
                eq(false), isNull(),
                eq(false), isNull());
        assertEquals("", sesion.getPeso() == null ? "" : sesion.getPeso());
        assertEquals("1.70", sesion.getAltura());
    }

    private static Usuario usuarioFresco(String peso, String altura, String sangre) {
        Usuario usuario = new Usuario();
        usuario.setId(7);
        usuario.setCorreo("ana.lopez@exampleclinic.test");
        usuario.setPeso(peso);
        usuario.setAltura(altura);
        usuario.setTipoDeSangre(sangre);
        return usuario;
    }
}
