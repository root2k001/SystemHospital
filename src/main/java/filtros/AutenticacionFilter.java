package filtros;

import com.google.gson.Gson;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import models.Usuario;

import java.io.IOException;
import java.util.Collections;
import java.util.Set;

/**
 * Central session check for private pages and servlets.
 */
public class AutenticacionFilter implements Filter {

    private static final Gson GSON = new Gson();
    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/Login.jsp",
            "/Register.jsp",
            "/index.jsp",
            "/Autentificacion"
    );

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getServletPath();
        if (path == null) {
            path = "";
        }

        if (isPublic(path)) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = httpRequest.getSession(false);
        Usuario usuario = session == null ? null : (Usuario) session.getAttribute("usuarioLogeado");
        if (usuario != null) {
            chain.doFilter(request, response);
            return;
        }

        if (isPageRequest(path)) {
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/Login.jsp");
            return;
        }

        httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        httpResponse.setContentType("application/json");
        httpResponse.setCharacterEncoding("UTF-8");
        httpResponse.getWriter().write(GSON.toJson(Collections.singletonMap("error", "Sesión no activa.")));
    }

    private boolean isPublic(String path) {
        if (path.isEmpty() || "/".equals(path)) {
            return true;
        }
        if (PUBLIC_PATHS.contains(path)) {
            return true;
        }
        return path.startsWith("/css/") || path.startsWith("/js/");
    }

    private boolean isPageRequest(String path) {
        return path.endsWith(".jsp") || path.endsWith(".html");
    }
}
