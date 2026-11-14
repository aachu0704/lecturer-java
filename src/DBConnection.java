
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String DEFAULT_URL =
        "jdbc:mysql://127.0.0.1:3306/lecturer_availability?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("MySQL Driver not found: " + e.getMessage());
        }
    }

    public static Connection getConnection() throws SQLException {
        String url = System.getenv("DB_URL") != null
                ? System.getenv("DB_URL") : DEFAULT_URL;

        String user = System.getenv("DB_USER") != null
                ? System.getenv("DB_USER") : DEFAULT_USER;

        String pass = System.getenv("DB_PASS") != null
                ? System.getenv("DB_PASS") : DEFAULT_PASSWORD;

        return DriverManager.getConnection(url, user, pass);
    }

    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (Exception e) {
            System.err.println("Database test failed: " + e.getMessage());
            return false;
        }
    }
}
