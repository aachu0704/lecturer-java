import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.*;
import java.util.*;

/**
 * Manages MySQL JDBC connections, prepared statement helpers, and password hashing.
 */
public class DBConnection {
    private static final String DEFAULT_URL =
        "jdbc:mysql://127.0.0.1:3306/lecturer_availability?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";

    static {
        try { Class.forName("com.mysql.cj.jdbc.Driver"); }
        catch (ClassNotFoundException e) { System.err.println("MySQL Driver not found: " + e.getMessage()); }
    }

    public static Connection getConnection() throws SQLException {
        String url = System.getenv("DB_URL") != null ? System.getenv("DB_URL") : DEFAULT_URL;
        String user = System.getenv("DB_USER") != null ? System.getenv("DB_USER") : DEFAULT_USER;
        String pass = System.getenv("DB_PASS") != null ? System.getenv("DB_PASS") : DEFAULT_PASSWORD;
        return DriverManager.getConnection(url, user, pass);
    }

    public static boolean testConnection() {
        try (Connection c = getConnection()) { return c != null && !c.isClosed(); }
        catch (Exception e) { return false; }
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
