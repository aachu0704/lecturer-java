import java.sql.SQLException;
import java.time.LocalTime;
import java.util.*;

/**
 * Data Access Object for lecturers, weekly timetable slots, and ratings/feedback.
 */
public class LecturerDAO {
    private static final Set<String> DAYS = Set.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY");

    public List<Map<String, Object>> getAll(String search, String dept, String status) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT l.id, l.user_id, l.name, l.email, l.department, l.subject, l.room_number, l.status, l.message, l.updated_at, " +
            "COALESCE(r.avg_rating, 0) AS avg_rating, COALESCE(r.review_count, 0) AS review_count " +
            "FROM lecturers l LEFT JOIN (SELECT lecturer_id, ROUND(AVG(rating),1) AS avg_rating, COUNT(*) AS review_count " +
            "FROM feedback GROUP BY lecturer_id) r ON l.id = r.lecturer_id WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND (l.name LIKE ? OR l.subject LIKE ?)");
            String term = "%" + search.trim() + "%";
            params.add(term); params.add(term);
        }
        if (dept != null && !dept.isBlank() && !"ALL".equalsIgnoreCase(dept)) {
            sql.append(" AND l.department = ?"); params.add(dept.trim());
        }
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND l.status = ?"); params.add(status.trim().toUpperCase());
        }
        sql.append(" ORDER BY l.name ASC");
        return DBConnection.query(sql.toString(), params.toArray());
    }

    public Map<String, Object> getById(int id) throws SQLException {
        return DBConnection.queryOne(
            "SELECT id, user_id, name, email, department, subject, room_number, status, message, updated_at FROM lecturers WHERE id = ?", id);
    }

    public Map<String, Object> getByUserId(int userId) throws SQLException {
        return DBConnection.queryOne(
            "SELECT id, user_id, name, email, department, subject, room_number, status, message, updated_at FROM lecturers WHERE user_id = ?", userId);
    }

    public List<String> getDepartments() throws SQLException {
        List<String> depts = new ArrayList<>();
        for (Map<String, Object> row : DBConnection.query("SELECT DISTINCT department FROM lecturers ORDER BY department")) {
            depts.add((String) row.get("department"));
        }
        return depts;
    }

    public boolean updateStatus(int id, String status, String message, String roomNumber) throws SQLException {
        return DBConnection.execute(
            "UPDATE lecturers SET status = ?, message = ?, room_number = ?, updated_at = NOW() WHERE id = ?",
            status.toUpperCase(), message != null ? message.trim() : "", roomNumber != null ? roomNumber.trim() : "", id) > 0;
    }

    public List<Map<String, Object>> getTimetable(int lecturerId) throws SQLException {
        return DBConnection.query(
            "SELECT id, lecturer_id, day_of_week, start_time, end_time, slot_status, title, room_number " +
            "FROM timetable_slots WHERE lecturer_id = ? " +
            "ORDER BY FIELD(day_of_week,'MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY'), start_time ASC", lecturerId);
    }

    public List<Map<String, Object>> getBookedSlots(int lecturerId, String date) throws SQLException {
        if (date == null || date.isBlank()) return List.of();
        return DBConnection.query(
            "SELECT id, start_time, end_time, status FROM appointments " +
            "WHERE lecturer_id = ? AND appointment_date = ? AND status IN ('PENDING','ACCEPTED','RESCHEDULED') ORDER BY start_time",
            lecturerId, date.trim());
    }

    public String saveSlot(int lecturerId, int slotId, String day, String start, String end, String slotStatus, String title, String room) throws SQLException {
        String d = day == null ? "" : day.trim().toUpperCase();
        String st = slotStatus == null ? "AVAILABLE" : slotStatus.trim().toUpperCase();
        if (!DAYS.contains(d)) return "Invalid day of week.";
        if (!"AVAILABLE".equals(st) && !"OCCUPIED".equals(st)) return "Slot status must be AVAILABLE or OCCUPIED.";
        LocalTime sTime, eTime;
        try { sTime = LocalTime.parse(start.trim()); eTime = LocalTime.parse(end.trim()); }
        catch (Exception e) { return "Invalid start or end time format."; }
        if (!sTime.isBefore(eTime)) return "End time must be after start time.";

        List<Map<String, Object>> overlap = DBConnection.query(
            "SELECT id FROM timetable_slots WHERE lecturer_id = ? AND day_of_week = ? AND id <> ? AND start_time < ? AND end_time > ?",
            lecturerId, d, slotId, eTime.toString(), sTime.toString());
        if (!overlap.isEmpty()) return "This slot overlaps an existing slot on " + d + ".";

        String t = title != null ? title.trim() : "";
        String r = room != null ? room.trim() : "";
        if (slotId > 0) {
            int updated = DBConnection.execute(
                "UPDATE timetable_slots SET day_of_week=?, start_time=?, end_time=?, slot_status=?, title=?, room_number=? WHERE id=? AND lecturer_id=?",
                d, sTime.toString(), eTime.toString(), st, t, r, slotId, lecturerId);
            return updated > 0 ? null : "Timetable slot not found.";
        }
        DBConnection.execute(
            "INSERT INTO timetable_slots (lecturer_id, day_of_week, start_time, end_time, slot_status, title, room_number) VALUES (?,?,?,?,?,?,?)",
            lecturerId, d, sTime.toString(), eTime.toString(), st, t, r);
        return null;
    }

    public boolean deleteSlot(int lecturerId, int slotId) throws SQLException {
        return DBConnection.execute("DELETE FROM timetable_slots WHERE id = ? AND lecturer_id = ?", slotId, lecturerId) > 0;
    }

    public List<Map<String, Object>> getFeedback(int lecturerId) throws SQLException {
        return DBConnection.query(
            "SELECT f.id, f.rating, f.comment, f.created_at, u.name AS student_name, a.appointment_date " +
            "FROM feedback f JOIN users u ON f.student_id = u.id JOIN appointments a ON f.appointment_id = a.id " +
            "WHERE f.lecturer_id = ? ORDER BY f.created_at DESC", lecturerId);
    }
}
