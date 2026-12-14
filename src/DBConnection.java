import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.*;
import java.util.*;

/**
 * Manages MySQL JDBC connections via environment variables, safe DB initialization,
 * prepared statement helpers, and password hashing.
 */
public class DBConnection {
    static {
        try { Class.forName("com.mysql.cj.jdbc.Driver"); }
        catch (ClassNotFoundException e) { System.err.println("MySQL Driver not found: " + e.getMessage()); }
    }

    private static String env(String key) {
        String v = System.getenv(key);
        return (v != null && !v.isBlank()) ? v.trim() : null;
    }

    public static Connection getConnection() throws SQLException {
        String url = env("DB_URL");
        String user = env("DB_USER");
        String pass = System.getenv("DB_PASS");

        // Fallback to Railway's built-in MySQL variables if DB_URL is unset
        if (url == null && env("MYSQLHOST") != null) {
            String host = env("MYSQLHOST");
            String port = env("MYSQLPORT") != null ? env("MYSQLPORT") : "3306";
            String db = env("MYSQLDATABASE") != null ? env("MYSQLDATABASE") : "railway";
            url = "jdbc:mysql://" + host + ":" + port + "/" + db + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
            if (user == null) user = env("MYSQLUSER");
            if (pass == null) pass = System.getenv("MYSQLPASSWORD");
        }

        if (url == null || user == null || pass == null) {
            throw new SQLException("Database configuration missing: set DB_URL, DB_USER, and DB_PASS environment variables.");
        }
        return DriverManager.getConnection(url, user, pass);
    }

    public static boolean testConnection() {
        try (Connection c = getConnection()) { return c != null && !c.isClosed(); }
        catch (Exception e) { return false; }
    }

    /** Safely initializes schema (CREATE TABLE IF NOT EXISTS) and optional demo seed data. */
    public static void initDatabase() {
        if ("false".equalsIgnoreCase(env("AUTO_INIT_DB"))) return;
        try (Connection c = getConnection()) {
            runSqlFile(c, resolveSqlPath("database/schema.sql"));
            if ("true".equalsIgnoreCase(env("SEED_SAMPLE_DATA"))) {
                try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
                    if (rs.next() && rs.getInt(1) == 0) {
                        runSqlFile(c, resolveSqlPath("database/sample_data.sql"));
                        System.out.println("[DBConnection] Seeded initial sample data safely.");
                    }
                }
            }
            System.out.println("[DBConnection] Database schema verified.");
        } catch (Exception e) {
            System.err.println("[DBConnection] Startup DB init skipped/failed: " + e.getMessage());
        }
    }

    private static Path resolveSqlPath(String rel) {
        Path p = Paths.get(rel);
        return Files.exists(p) ? p : Paths.get("lecturer-java", rel);
    }

    private static void runSqlFile(Connection c, Path path) throws IOException, SQLException {
        if (!Files.exists(path)) return;
        StringBuilder cleaned = new StringBuilder();
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            if (!line.trim().startsWith("--")) cleaned.append(line).append('\n');
        }
        try (Statement st = c.createStatement()) {
            for (String stmt : cleaned.toString().split(";")) {
                String sql = stmt.trim();
                if (!sql.isEmpty()) st.execute(sql);
            }
        }
    }

    public static List<Map<String, Object>> query(String sql, Object... params) throws SQLException {
        try (Connection c = getConnection(); PreparedStatement ps = bind(c, sql, false, params); ResultSet rs = ps.executeQuery()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            ResultSetMetaData meta = rs.getMetaData();
            int cols = meta.getColumnCount();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= cols; i++) {
                    Object val = rs.getObject(i);
                    if (val instanceof Timestamp || val instanceof java.sql.Date || val instanceof Time) val = val.toString();
                    else if (val instanceof BigDecimal bd) val = bd.doubleValue();
                    row.put(toCamel(meta.getColumnLabel(i)), val);
                }
                rows.add(row);
            }
            return rows;
        }
    }

    public static Map<String, Object> queryOne(String sql, Object... params) throws SQLException {
        List<Map<String, Object>> rows = query(sql, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public static int execute(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = bind(c, sql, false, params)) { return ps.executeUpdate(); }
    }

    public static int execute(String sql, Object... params) throws SQLException {
        try (Connection c = getConnection()) { return execute(c, sql, params); }
    }

    public static int insertId(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = bind(c, sql, true, params)) {
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { return keys.next() ? keys.getInt(1) : -1; }
        }
    }

    private static PreparedStatement bind(Connection c, String sql, boolean keys, Object... params) throws SQLException {
        PreparedStatement ps = keys ? c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS) : c.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
        return ps;
    }

    private static String toCamel(String s) {
        StringBuilder sb = new StringBuilder();
        boolean up = false;
        for (char ch : s.toCharArray()) {
            if (ch == '_') up = true;
            else { sb.append(up ? Character.toUpperCase(ch) : ch); up = false; }
        }
        return sb.toString();
    }

    /** Hashes passwords with salted PBKDF2WithHmacSHA256 (returns saltHex:hashHex). */
    public static String hashPassword(String password) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            return HexFormat.of().formatHex(salt) + ":" + pbkdf2(password, salt);
        } catch (Exception e) { throw new RuntimeException("Hashing error", e); }
    }

    /** Verifies PBKDF2 (salt:hash) and legacy SHA-256 hex hashes. */
    public static boolean verifyPassword(String raw, String stored) {
        if (raw == null || stored == null) return false;
        try {
            if (stored.contains(":")) {
                String[] parts = stored.split(":", 2);
                byte[] salt = HexFormat.of().parseHex(parts[0]);
                return MessageDigest.isEqual(pbkdf2(raw, salt).getBytes(StandardCharsets.UTF_8), parts[1].getBytes(StandardCharsets.UTF_8));
            }
            byte[] sha = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(HexFormat.of().formatHex(sha).getBytes(StandardCharsets.UTF_8), stored.toLowerCase().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { return false; }
    }

    private static String pbkdf2(String password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 65536, 256);
        return HexFormat.of().formatHex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());
    }
}
