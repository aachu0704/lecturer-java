import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object for lecturers using PreparedStatements and SHA-256 hashing.
 */
public class LecturerDAO {

    public static String hashPassword(String password) {
        if (password == null) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not supported", e);
        }
    }

    private Lecturer mapRow(ResultSet rs) throws SQLException {
        Lecturer l = new Lecturer();
        l.setId(rs.getInt("id"));
        l.setName(rs.getString("name"));
        l.setEmail(rs.getString("email"));
        l.setPassword(rs.getString("password"));
        l.setDepartment(rs.getString("department"));
        l.setSubject(rs.getString("subject"));
        l.setRoomNumber(rs.getString("room_number"));
        l.setStatus(rs.getString("status"));
        l.setMessage(rs.getString("message"));
        Timestamp ts = rs.getTimestamp("updated_at");
        l.setUpdatedAt(ts != null ? ts.toString() : "");
        return l;
    }

    public List<Lecturer> getAll(String search, String dept, String status) throws SQLException {
        List<Lecturer> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM lecturers WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (search != null && !search.trim().isEmpty()) {
            sql.append(" AND (name LIKE ? OR subject LIKE ?)");
            String term = "%" + search.trim() + "%";
            params.add(term);
            params.add(term);
        }
        if (dept != null && !dept.trim().isEmpty() && !dept.equalsIgnoreCase("ALL")) {
            sql.append(" AND department = ?");
            params.add(dept.trim());
        }
        if (status != null && !status.trim().isEmpty() && !status.equalsIgnoreCase("ALL")) {
            sql.append(" AND status = ?");
            params.add(status.trim().toUpperCase());
        }
        sql.append(" ORDER BY name ASC");

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Lecturer l = mapRow(rs);
                    l.setPassword(null); // Never expose password in public listing
                    list.add(l);
                }
            }
        }
        return list;
    }

    public Lecturer getById(int id) throws SQLException {
        String sql = "SELECT * FROM lecturers WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public Lecturer getByEmail(String email) throws SQLException {
        String sql = "SELECT * FROM lecturers WHERE email = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public boolean updateStatus(int id, String status, String message, String roomNumber) throws SQLException {
        String sql = "UPDATE lecturers SET status = ?, message = ?, room_number = ?, updated_at = NOW() WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.toUpperCase());
            ps.setString(2, message != null ? message.trim() : "");
            ps.setString(3, roomNumber != null ? roomNumber.trim() : "");
            ps.setInt(4, id);
            return ps.executeUpdate() > 0;
        }
    }

    public List<String> getDepartments() throws SQLException {
        List<String> depts = new ArrayList<>();
        String sql = "SELECT DISTINCT department FROM lecturers ORDER BY department";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                depts.add(rs.getString("department"));
            }
        }
        return depts;
    }
}
