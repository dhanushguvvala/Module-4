import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Creates database connections. Credentials are NOT hard-coded:
 * they come from environment variables (DB_URL, DB_USER, DB_PASSWORD)
 * or from db.properties.
 */
public class DBConnection {
    private static final Properties props = new Properties();

    static {
        try (FileInputStream in = new FileInputStream("db.properties")) {
            props.load(in);
        } catch (IOException e) {
            System.out.println("Note: db.properties not found, using environment variables.");
        }
    }

    private static String get(String envName, String propName) {
        String env = System.getenv(envName);
        return env != null ? env : props.getProperty(propName);
    }

    public static Connection getConnection() throws SQLException {
        String url = get("DB_URL", "db.url");
        String user = get("DB_USER", "db.user");
        String password = get("DB_PASSWORD", "db.password");
        if (url == null || user == null) {
            throw new SQLException("Database settings missing. Check db.properties.");
        }
        return DriverManager.getConnection(url, user, password);
    }
}
