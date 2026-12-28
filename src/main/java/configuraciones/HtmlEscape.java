package configuraciones;

/**
 * Escapes user-controlled text for HTML body and attribute contexts.
 */
public final class HtmlEscape {

    private HtmlEscape() {
    }

    public static String html(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    public static String attr(String value) {
        return html(value);
    }

    /**
     * Returns a profile image source only when it is a previously validated
     * image data URL. Anything else is omitted so it cannot break out of
     * an HTML attribute or execute as a script URL.
     */
    public static String safeImageSrc(String foto) {
        if (foto == null || foto.isBlank()) {
            return "";
        }
        String trimmed = foto.trim();
        if (trimmed.startsWith("data:image/jpeg;base64,")
                || trimmed.startsWith("data:image/jpg;base64,")
                || trimmed.startsWith("data:image/png;base64,")
                || trimmed.startsWith("data:image/webp;base64,")
                || trimmed.startsWith("data:image/gif;base64,")) {
            return trimmed;
        }
        return "";
    }
}
