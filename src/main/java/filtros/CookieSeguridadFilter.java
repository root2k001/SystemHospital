package filtros;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

import java.io.IOException;

/**
 * Adds HttpOnly and SameSite=Lax to session cookies. Secure is enabled when
 * SESSION_COOKIE_SECURE=true (HTTPS deployments).
 */
public class CookieSeguridadFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        chain.doFilter(request, new CookieResponseWrapper(httpResponse));
    }

    private static final class CookieResponseWrapper extends HttpServletResponseWrapper {
        CookieResponseWrapper(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void addHeader(String name, String value) {
            super.addHeader(name, hardenCookieHeader(name, value));
        }

        @Override
        public void setHeader(String name, String value) {
            super.setHeader(name, hardenCookieHeader(name, value));
        }

        private String hardenCookieHeader(String name, String value) {
            if (name == null || value == null || !"Set-Cookie".equalsIgnoreCase(name)) {
                return value;
            }
            if (!value.regionMatches(true, 0, "JSESSIONID", 0, "JSESSIONID".length())) {
                return value;
            }
            String hardened = value;
            if (!containsCookieAttribute(hardened, "HttpOnly")) {
                hardened += "; HttpOnly";
            }
            if (!containsCookieAttribute(hardened, "SameSite")) {
                hardened += "; SameSite=Lax";
            }
            if (cookieSecureEnabled() && !containsCookieAttribute(hardened, "Secure")) {
                hardened += "; Secure";
            }
            return hardened;
        }

        private boolean containsCookieAttribute(String header, String attribute) {
            String[] parts = header.split(";");
            for (String part : parts) {
                if (part.trim().equalsIgnoreCase(attribute)
                        || part.trim().regionMatches(true, 0, attribute + "=", 0, attribute.length() + 1)) {
                    return true;
                }
            }
            return false;
        }

        private boolean cookieSecureEnabled() {
            String value = System.getenv("SESSION_COOKIE_SECURE");
            if (value == null || value.isBlank()) {
                value = System.getProperty("SESSION_COOKIE_SECURE");
            }
            return value != null && ("true".equalsIgnoreCase(value.trim()) || "1".equals(value.trim()));
        }
    }
}
