package filtros;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AutenticacionFilterTest {

    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;
    @Mock
    private FilterChain chain;
    @Mock
    private HttpSession session;

    private AutenticacionFilter filter;
    private StringWriter body;

    @BeforeEach
    void setUp() throws Exception {
        filter = new AutenticacionFilter();
        body = new StringWriter();
    }

    @Test
    void paginaPrivadaSinSesionRedirigeAlLogin() throws Exception {
        when(request.getServletPath()).thenReturn("/MisCitas.jsp");
        when(request.getSession(false)).thenReturn(null);
        when(request.getContextPath()).thenReturn("");

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/Login.jsp");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void servletPrivadoSinSesionResponde401() throws Exception {
        when(request.getServletPath()).thenReturn("/CitasServlet");
        when(request.getSession(false)).thenReturn(null);
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(chain, never()).doFilter(request, response);
        assertTrue(body.toString().contains("Sesión no activa."));
    }

    @Test
    void sesionSinUsuarioTambienBloquea() throws Exception {
        when(request.getServletPath()).thenReturn("/GestionPacientesServlet");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("usuarioLogeado")).thenReturn(null);
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void usuarioAutenticadoContinuaLaCadena() throws Exception {
        when(request.getServletPath()).thenReturn("/CitasServlet");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("usuarioLogeado")).thenReturn(new Usuario());

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }

    @Test
    void rutasPublicasNoExigenSesion() throws Exception {
        when(request.getServletPath()).thenReturn("/Login.jsp");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(request, never()).getSession(false);
    }

    @Test
    void autenticacionYRecursosEstaticosSonPublicos() throws Exception {
        when(request.getServletPath()).thenReturn("/Autentificacion");
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);

        when(request.getServletPath()).thenReturn("/js/agendarCita.js");
        filter.doFilter(request, response, chain);
        verify(chain, org.mockito.Mockito.times(2)).doFilter(request, response);
    }
}
