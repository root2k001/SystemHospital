package configuraciones;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/**
 * JSON helpers for HTTP responses and inline JSP script blocks.
 * HTML escaping prevents {@code </script>} breakouts.
 */
public final class JsonViews {

    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .create();

    private JsonViews() {
    }

    public static Gson gson() {
        return GSON;
    }

    public static String toJson(Object value) {
        return GSON.toJson(value);
    }

    /**
     * Serializes a value for embedding inside an inline {@code <script>} block.
     * Gson escapes {@code <}, {@code >}, {@code &} and {@code =} by default.
     */
    public static String toScriptJson(Object value) {
        return GSON.toJson(value);
    }
}
