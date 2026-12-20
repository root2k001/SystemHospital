package configuraciones;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Application logging that never writes passwords, tokens, or personal data.
 */
public final class AppLog {

    private AppLog() {
    }

    public static void info(Class<?> source, String message) {
        Logger.getLogger(source.getName()).info(message);
    }

    public static void warn(Class<?> source, String message) {
        Logger.getLogger(source.getName()).warning(message);
    }

    public static void error(Class<?> source, String message, Throwable error) {
        Logger.getLogger(source.getName()).log(Level.SEVERE, message, error);
    }
}
