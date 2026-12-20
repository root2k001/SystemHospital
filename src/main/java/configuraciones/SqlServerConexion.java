package configuraciones;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens SQL Server connections from environment variables.
 * Required: DB_USER, DB_PASSWORD.
 * Optional: DB_HOST, DB_PORT, DB_NAME, DB_ENCRYPT, DB_TRUST_SERVER_CERTIFICATE.
 */
public final class SqlServerConexion {

    private SqlServerConexion() {
    }

    public static Connection conectar() throws SQLException {
        String host = envOrDefault("DB_HOST", "localhost");
        String port = envOrDefault("DB_PORT", "1433");
        String database = envOrDefault("DB_NAME", "SystemHospital");
        String user = requiredEnv("DB_USER");
        String password = requiredEnv("DB_PASSWORD");
        String encrypt = envOrDefault("DB_ENCRYPT", "true");
        String trustServerCertificate = envOrDefault("DB_TRUST_SERVER_CERTIFICATE", "true");

        String url = "jdbc:sqlserver://" + host + ":" + port + ";"
                + "databaseName=" + database + ";"
                + "encrypt=" + encrypt + ";"
                + "trustServerCertificate=" + trustServerCertificate + ";";

        try {
            Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("No se encontró el driver JDBC de SQL Server.", e);
        }

        return DriverManager.getConnection(url, user, password);
    }

    private static String requiredEnv(String name) throws SQLException {
        String value = firstNonBlank(System.getenv(name), System.getProperty(name));
        if (value == null) {
            throw new SQLException("Falta la variable de entorno " + name + ".");
        }
        return value;
    }

    private static String envOrDefault(String name, String defaultValue) {
        String value = firstNonBlank(System.getenv(name), System.getProperty(name));
        return value != null ? value : defaultValue;
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (second != null && !second.isBlank()) {
            return second.trim();
        }
        return null;
    }
}
