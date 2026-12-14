import java.sql.*;
import java.time.*;
import java.util.*;

/**
 * Data Access Object for authentication, appointments, notifications, feedback, and admin operations.
 */
public class PortalDAO {
    private final LecturerDAO lecturerDAO = new LecturerDAO();

    public Map<String, Object> authenticate(String email, String password) throws SQLException {
        Map<String, Object> u = DBConnection.queryOne(
            "SELECT id, name, email, password, role, department, is_active FROM users WHERE email = ?", email.trim());
        if (u == null || !asBool(u.get("isActive")) || !DBConnection.verifyPassword(password, (String) u.get("password"))) {
            return null;
        }
        u.remove("password");
        if ("LECTURER".equals(u.get("role"))) u.put("lecturer", lecturerDAO.getByUserId(asInt(u.get("id"))));
        return u;
    }

    public String registerStudent(String name, String email, String password, String dept) throws SQLException {
        if (isBlank(name) || isBlank(email) || isBlank(password)) return "Name, email, and password are required.";
        if (!email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return "Invalid email address.";
        if (password.length() < 6) return "Password must be at least 6 characters.";
        if (DBConnection.queryOne("SELECT id FROM users WHERE email = ?", email.trim()) != null) {
            return "An account with this email already exists.";
        }
        DBConnection.execute(
            "INSERT INTO users (name, email, password, role, department, is_active) VALUES (?,?,?,'STUDENT',?,1)",
            name.trim(), email.trim(), DBConnection.hashPassword(password), dept != null ? dept.trim() : "");
        return null;
    }

    public List<Map<String, Object>> getAppointments(String role, int userId, int lecturerId, String status) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT a.id, a.student_id, a.lecturer_id, a.slot_id, a.appointment_date, a.start_time, a.end_time, " +
            "a.reason, a.status, a.lecturer_note, a.created_at, u.name AS student_name, u.email AS student_email, " +
            "l.name AS lecturer_name, l.department, l.room_number, f.id AS feedback_id, f.rating, f.comment AS feedback_comment " +
            "FROM appointments a JOIN users u ON a.student_id = u.id JOIN lecturers l ON a.lecturer_id = l.id " +
            "LEFT JOIN feedback f ON f.appointment_id = a.id WHERE 1=1");
        List<Object> p = new ArrayList<>();
        if ("STUDENT".equals(role)) { sql.append(" AND a.student_id = ?"); p.add(userId); }
        else if ("LECTURER".equals(role)) { sql.append(" AND a.lecturer_id = ?"); p.add(lecturerId); }
        if (!isBlank(status) && !"ALL".equalsIgnoreCase(status)) { sql.append(" AND a.status = ?"); p.add(status.trim().toUpperCase()); }
        sql.append(" ORDER BY a.appointment_date DESC, a.start_time DESC");
        return DBConnection.query(sql.toString(), p.toArray());
    }

    public String bookAppointment(int studentId, int lecturerId, int slotId, String dateStr, String startStr, String endStr, String reason) throws SQLException {
        if (isBlank(dateStr) || isBlank(startStr) || isBlank(endStr) || isBlank(reason)) {
            return "Date, start time, end time, and reason are required.";
        }
        LocalDate date; LocalTime start, end;
        try {
            date = LocalDate.parse(dateStr.trim());
            start = LocalTime.parse(startStr.trim());
            end = LocalTime.parse(endStr.trim());
        } catch (Exception e) { return "Invalid date or time format."; }
        if (!LocalDateTime.of(date, start).isAfter(LocalDateTime.now())) return "Cannot book an appointment in the past.";
        if (!start.isBefore(end)) return "End time must be after start time.";

        Map<String, Object> lec = DBConnection.queryOne("SELECT id, user_id, name FROM lecturers WHERE id = ?", lecturerId);
        if (lec == null) return "Selected lecturer not found.";

        String day = date.getDayOfWeek().name();
        if (slotId > 0) {
            Map<String, Object> slot = DBConnection.queryOne(
                "SELECT id, day_of_week, slot_status FROM timetable_slots WHERE id = ? AND lecturer_id = ?", slotId, lecturerId);
            if (slot == null || !day.equals(slot.get("dayOfWeek")) || !"AVAILABLE".equals(slot.get("slotStatus"))) {
                return "Selected timetable slot is not available for that date.";
            }
        }
        String conflict = checkConflicts(lecturerId, studentId, date, start, end, -1);
        if (conflict != null) return conflict;

        try (Connection c = DBConnection.getConnection()) {
            int apptId = DBConnection.insertId(c,
                "INSERT INTO appointments (student_id, lecturer_id, slot_id, appointment_date, start_time, end_time, reason, status) VALUES (?,?,?,?,?,?,?,'PENDING')",
                studentId, lecturerId, slotId > 0 ? slotId : null, date.toString(), start.toString(), end.toString(), reason.trim());
            if (lec.get("userId") != null) {
                notify(c, asInt(lec.get("userId")), apptId, "New Appointment Request",
                    "New appointment request on " + date + " (" + start + " - " + end + ").", "INFO");
            }
        }
        return null;
    }

    public String updateAppointment(String role, int actorUserId, int actorLecturerId, int apptId, String action,
                                    String dateStr, String startStr, String endStr, String note) throws SQLException {
        Map<String, Object> a = DBConnection.queryOne(
            "SELECT a.*, l.name AS lecturer_name FROM appointments a JOIN lecturers l ON a.lecturer_id = l.id WHERE a.id = ?", apptId);
        if (a == null) return "Appointment not found.";
        String cur = (String) a.get("status");
        String act = action == null ? "" : action.trim().toLowerCase();
        String lecNote = note != null ? note.trim() : "";

        if ("cancel".equals(act)) {
            if (!"STUDENT".equals(role) || asInt(a.get("studentId")) != actorUserId) return "Unauthorized to cancel this appointment.";
            if (!Set.of("PENDING", "ACCEPTED", "RESCHEDULED").contains(cur)) return "This appointment can no longer be cancelled.";
            DBConnection.execute("UPDATE appointments SET status = 'CANCELLED' WHERE id = ?", apptId);
            return null;
        }
        if (!"LECTURER".equals(role) || asInt(a.get("lecturerId")) != actorLecturerId) return "Unauthorized action on appointment.";

        String lecName = (String) a.get("lecturerName");
        int studentId = asInt(a.get("studentId"));
        try (Connection c = DBConnection.getConnection()) {
            switch (act) {
                case "accept" -> {
                    if (!Set.of("PENDING", "RESCHEDULED").contains(cur)) return "Only pending or rescheduled requests can be accepted.";
                    DBConnection.execute(c, "UPDATE appointments SET status='ACCEPTED', lecturer_note=? WHERE id=?", lecNote, apptId);
                    notify(c, studentId, apptId, "Appointment Confirmed",
                        lecName + " accepted your appointment on " + a.get("appointmentDate") + " at " + a.get("startTime") + ".", "CONFIRMED");
                }
                case "reject" -> {
                    if (!Set.of("PENDING", "ACCEPTED", "RESCHEDULED").contains(cur)) return "Cannot reject this appointment.";
                    DBConnection.execute(c, "UPDATE appointments SET status='REJECTED', lecturer_note=? WHERE id=?", lecNote, apptId);
                    notify(c, studentId, apptId, "Appointment Rejected",
                        lecName + " declined your appointment on " + a.get("appointmentDate") + (lecNote.isEmpty() ? "." : ": " + lecNote), "REJECTED");
                }
                case "reschedule" -> {
                    if (isBlank(dateStr) || isBlank(startStr) || isBlank(endStr)) return "New date, start time, and end time are required.";
                    LocalDate d; LocalTime s, e;
                    try { d = LocalDate.parse(dateStr.trim()); s = LocalTime.parse(startStr.trim()); e = LocalTime.parse(endStr.trim()); }
                    catch (Exception ex) { return "Invalid date or time format."; }
                    if (!LocalDateTime.of(d, s).isAfter(LocalDateTime.now())) return "Cannot reschedule to a past date/time.";
                    if (!s.isBefore(e)) return "End time must be after start time.";
                    String conflict = checkConflicts(actorLecturerId, -1, d, s, e, apptId);
                    if (conflict != null) return conflict;
                    DBConnection.execute(c,
                        "UPDATE appointments SET appointment_date=?, start_time=?, end_time=?, status='RESCHEDULED', lecturer_note=? WHERE id=?",
                        d.toString(), s.toString(), e.toString(), lecNote, apptId);
                    notify(c, studentId, apptId, "Appointment Rescheduled",
                        lecName + " rescheduled your appointment to " + d + " (" + s + " - " + e + ").", "RESCHEDULED");
                }
                case "complete" -> {
                    if (!Set.of("ACCEPTED", "RESCHEDULED").contains(cur)) return "Only accepted appointments can be marked completed.";
                    DBConnection.execute(c, "UPDATE appointments SET status='COMPLETED', lecturer_note=? WHERE id=?", lecNote, apptId);
                    notify(c, studentId, apptId, "Appointment Completed",
                        "Your session with " + lecName + " is complete. You can now submit feedback & rating!", "INFO");
                }
                default -> { return "Unsupported appointment action."; }
            }
        }
        return null;
    }

    private String checkConflicts(int lecturerId, int studentId, LocalDate date, LocalTime start, LocalTime end, int excludeApptId) throws SQLException {
        String day = date.getDayOfWeek().name();
        if (!"SUNDAY".equals(day)) {
            List<Map<String, Object>> occ = DBConnection.query(
                "SELECT id FROM timetable_slots WHERE lecturer_id=? AND day_of_week=? AND slot_status='OCCUPIED' AND start_time < ? AND end_time > ?",
                lecturerId, day, end.toString(), start.toString());
            if (!occ.isEmpty()) return "Lecturer is marked OCCUPIED during this timetable slot.";
        }
        List<Map<String, Object>> lecBooked = DBConnection.query(
            "SELECT id FROM appointments WHERE lecturer_id=? AND appointment_date=? AND id<>? AND status IN ('PENDING','ACCEPTED','RESCHEDULED') AND start_time < ? AND end_time > ?",
            lecturerId, date.toString(), excludeApptId, end.toString(), start.toString());
        if (!lecBooked.isEmpty()) return "This time slot is already booked (double booking prevented).";
        if (studentId > 0) {
            List<Map<String, Object>> stuBooked = DBConnection.query(
                "SELECT id FROM appointments WHERE student_id=? AND appointment_date=? AND id<>? AND status IN ('PENDING','ACCEPTED','RESCHEDULED') AND start_time < ? AND end_time > ?",
                studentId, date.toString(), excludeApptId, end.toString(), start.toString());
            if (!stuBooked.isEmpty()) return "You already have another active appointment at this date and time.";
        }
        return null;
    }

    private void notify(Connection c, int userId, int apptId, String title, String msg, String type) throws SQLException {
        DBConnection.execute(c, "INSERT INTO notifications (user_id, appointment_id, title, message, type) VALUES (?,?,?,?,?)",
            userId, apptId, title, msg, type);
    }

    public Map<String, Object> getNotifications(int userId) throws SQLException {
        List<Map<String, Object>> list = DBConnection.query(
            "SELECT id, appointment_id, title, message, type, is_read, created_at FROM notifications WHERE user_id = ? ORDER BY created_at DESC LIMIT 50", userId);
        long unread = list.stream().filter(n -> !asBool(n.get("isRead"))).count();
        return Map.of("success", true, "notifications", list, "unreadCount", unread);
    }

    public void markNotificationRead(int userId, int notifId) throws SQLException {
        if (notifId > 0) DBConnection.execute("UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?", notifId, userId);
        else DBConnection.execute("UPDATE notifications SET is_read = 1 WHERE user_id = ?", userId);
    }

    public String submitFeedback(int studentId, int apptId, int rating, String comment) throws SQLException {
        if (rating < 1 || rating > 5) return "Rating must be between 1 and 5.";
        if (isBlank(comment)) return "Please enter a brief feedback comment.";
        Map<String, Object> a = DBConnection.queryOne("SELECT student_id, lecturer_id, status FROM appointments WHERE id = ?", apptId);
        if (a == null || asInt(a.get("studentId")) != studentId) return "Appointment not found.";
        if (!"COMPLETED".equals(a.get("status"))) return "Feedback can only be submitted after completed appointments.";
        if (DBConnection.queryOne("SELECT id FROM feedback WHERE appointment_id = ?", apptId) != null) {
            return "You have already submitted feedback for this appointment.";
        }
        DBConnection.execute("INSERT INTO feedback (appointment_id, lecturer_id, student_id, rating, comment) VALUES (?,?,?,?,?)",
            apptId, asInt(a.get("lecturerId")), studentId, rating, comment.trim());
        return null;
    }

    public Map<String, Object> getAdminOverview() throws SQLException {
        Map<String, Object> stats = DBConnection.queryOne(
            "SELECT " +
            "(SELECT COUNT(*) FROM lecturers) AS total_lecturers, " +
            "(SELECT COUNT(*) FROM lecturers WHERE status='AVAILABLE') AS available_lecturers, " +
            "(SELECT COUNT(*) FROM lecturers WHERE status='BUSY') AS busy_lecturers, " +
            "(SELECT COUNT(*) FROM lecturers WHERE status='ABSENT') AS absent_lecturers, " +
            "(SELECT COUNT(*) FROM users WHERE role='STUDENT') AS total_students, " +
            "(SELECT COUNT(*) FROM appointments) AS total_appointments, " +
            "(SELECT COUNT(*) FROM appointments WHERE status='PENDING') AS pending_appointments, " +
            "(SELECT COUNT(*) FROM appointments WHERE status='COMPLETED') AS completed_appointments, " +
            "(SELECT COUNT(*) FROM feedback) AS total_feedback, " +
            "(SELECT COALESCE(ROUND(AVG(rating),1),0) FROM feedback) AS avg_rating");
        List<Map<String, Object>> users = DBConnection.query(
            "SELECT id, name, email, role, department, is_active, created_at FROM users ORDER BY role, name");
        return Map.of("success", true, "stats", stats, "lecturers", lecturerDAO.getAll(null, null, null),
            "users", users, "appointments", getAppointments("ADMIN", 0, 0, null));
    }

    public String saveLecturer(int id, String name, String email, String pass, String dept, String subject, String room, String status) throws SQLException {
        if (isBlank(name) || isBlank(email) || isBlank(dept) || isBlank(subject) || isBlank(room)) return "All lecturer profile fields are required.";
        String st = Set.of("AVAILABLE", "BUSY", "ABSENT").contains(String.valueOf(status).toUpperCase()) ? status.toUpperCase() : "AVAILABLE";
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                if (id <= 0) {
                    if (isBlank(pass) || pass.length() < 6) return "Password (min 6 chars) is required for new lecturers.";
                    if (DBConnection.queryOne("SELECT id FROM users WHERE email = ?", email.trim()) != null) return "Email already in use.";
                    String hash = DBConnection.hashPassword(pass);
                    int uid = DBConnection.insertId(c,
                        "INSERT INTO users (name, email, password, role, department, is_active) VALUES (?,?,?,'LECTURER',?,1)",
                        name.trim(), email.trim(), hash, dept.trim());
                    DBConnection.execute(c,
                        "INSERT INTO lecturers (user_id, name, email, password, department, subject, room_number, status) VALUES (?,?,?,?,?,?,?,?)",
                        uid, name.trim(), email.trim(), hash, dept.trim(), subject.trim(), room.trim(), st);
                } else {
                    Map<String, Object> cur = lecturerDAO.getById(id);
                    if (cur == null) return "Lecturer not found.";
                    int uid = cur.get("userId") != null ? asInt(cur.get("userId")) : -1;
                    Map<String, Object> dup = DBConnection.queryOne("SELECT id FROM users WHERE email = ? AND id <> ?", email.trim(), uid);
                    if (dup != null) return "Email already used by another account.";
                    DBConnection.execute(c, "UPDATE lecturers SET name=?, email=?, department=?, subject=?, room_number=?, status=? WHERE id=?",
                        name.trim(), email.trim(), dept.trim(), subject.trim(), room.trim(), st, id);
                    if (uid > 0) DBConnection.execute(c, "UPDATE users SET name=?, email=?, department=? WHERE id=?",
                        name.trim(), email.trim(), dept.trim(), uid);
                    if (!isBlank(pass)) {
                        if (pass.length() < 6) return "New password must be at least 6 characters.";
                        String hash = DBConnection.hashPassword(pass);
                        DBConnection.execute(c, "UPDATE lecturers SET password=? WHERE id=?", hash, id);
                        if (uid > 0) DBConnection.execute(c, "UPDATE users SET password=? WHERE id=?", hash, uid);
                    }
                }
                c.commit();
                return null;
            } catch (SQLException e) { c.rollback(); throw e; }
        }
    }

    public boolean deleteLecturer(int id) throws SQLException {
        Map<String, Object> lec = lecturerDAO.getById(id);
        if (lec == null) return false;
        if (lec.get("userId") != null) return DBConnection.execute("DELETE FROM users WHERE id = ?", asInt(lec.get("userId"))) > 0;
        return DBConnection.execute("DELETE FROM lecturers WHERE id = ?", id) > 0;
    }

    public String saveUser(int adminId, int id, String name, String email, String pass, String role, String dept, boolean active) throws SQLException {
        if (isBlank(name) || isBlank(email)) return "Name and email are required.";
        String r = role == null ? "STUDENT" : role.trim().toUpperCase();
        if (!Set.of("ADMIN", "LECTURER", "STUDENT").contains(r)) return "Invalid role.";
        if (id == adminId && (!"ADMIN".equals(r) || !active)) return "You cannot deactivate or demote your own admin account.";
        if (id <= 0) {
            if (isBlank(pass) || pass.length() < 6) return "Password (min 6 chars) is required.";
            if (DBConnection.queryOne("SELECT id FROM users WHERE email = ?", email.trim()) != null) return "Email already exists.";
            DBConnection.execute("INSERT INTO users (name, email, password, role, department, is_active) VALUES (?,?,?,?,?,?)",
                name.trim(), email.trim(), DBConnection.hashPassword(pass), r, dept != null ? dept.trim() : "", active ? 1 : 0);
            return null;
        }
        if (DBConnection.queryOne("SELECT id FROM users WHERE email = ? AND id <> ?", email.trim(), id) != null) return "Email already used.";
        DBConnection.execute("UPDATE users SET name=?, email=?, role=?, department=?, is_active=? WHERE id=?",
            name.trim(), email.trim(), r, dept != null ? dept.trim() : "", active ? 1 : 0, id);
        if ("LECTURER".equals(r)) DBConnection.execute("UPDATE lecturers SET name=?, email=?, department=? WHERE user_id=?",
            name.trim(), email.trim(), dept != null ? dept.trim() : "", id);
        if (!isBlank(pass)) {
            if (pass.length() < 6) return "Password must be at least 6 characters.";
            String hash = DBConnection.hashPassword(pass);
            DBConnection.execute("UPDATE users SET password=? WHERE id=?", hash, id);
            DBConnection.execute("UPDATE lecturers SET password=? WHERE user_id=?", hash, id);
        }
        return null;
    }

    public String deleteUser(int adminId, int targetId) throws SQLException {
        if (adminId == targetId) return "You cannot delete your own account.";
        return DBConnection.execute("DELETE FROM users WHERE id = ?", targetId) > 0 ? null : "User not found.";
    }

    public static int asInt(Object o) { return o instanceof Number n ? n.intValue() : (o != null ? Integer.parseInt(o.toString()) : 0); }
    public static boolean asBool(Object o) { return o instanceof Boolean b ? b : (o instanceof Number n && n.intValue() != 0); }
    private static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
}
