import com.google.gson.Gson;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

/**
 * Unified servlet for Timetable, Appointments, Notifications, Feedback, and Admin APIs.
 */
@WebServlet(urlPatterns = {"/api/timetable/*", "/api/appointments/*", "/api/notifications/*", "/api/feedback/*", "/api/admin/*"})
public class PortalServlet extends HttpServlet {
    private final LecturerDAO lecturerDAO = new LecturerDAO();
    private final PortalDAO portalDAO = new PortalDAO();
    private final Gson gson = new Gson();

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        String uri = req.getRequestURI();
        boolean isPost = "POST".equalsIgnoreCase(req.getMethod());
        HttpSession s = req.getSession(false);
        String role = s != null ? (String) s.getAttribute("role") : null;
        int userId = s != null ? PortalDAO.asInt(s.getAttribute("userId")) : 0;
        int lecId = s != null ? PortalDAO.asInt(s.getAttribute("lecturerId")) : 0;

        try {
            if (uri.startsWith("/api/timetable")) {
                if (!isPost) {
                    int targetLec = req.getParameter("lecturer_id") != null ? intParam(req, "lecturer_id") : lecId;
                    write(resp, 200, Map.of("success", true, "slots", lecturerDAO.getTimetable(targetLec),
                        "bookedSlots", lecturerDAO.getBookedSlots(targetLec, req.getParameter("date"))));
                } else if (!requireRole(resp, role, userId, "LECTURER")) return;
                else handleTimetablePost(req, resp, lecId);
            } else if (uri.startsWith("/api/appointments")) {
                if (!requireAuth(resp, userId)) return;
                if (!isPost) {
                    write(resp, 200, Map.of("success", true, "appointments",
                        portalDAO.getAppointments(role, userId, lecId, req.getParameter("status"))));
                } else handleAppointmentPost(req, resp, role, userId, lecId);
            } else if (uri.startsWith("/api/notifications")) {
                if (!requireAuth(resp, userId)) return;
                if (!isPost) write(resp, 200, portalDAO.getNotifications(userId));
                else {
                    String act = req.getParameter("action");
                    portalDAO.markNotificationRead(userId, "read_all".equalsIgnoreCase(act) ? 0 : intParam(req, "id"));
                    write(resp, 200, portalDAO.getNotifications(userId));
                }
            } else if (uri.startsWith("/api/feedback")) {
                if (!isPost) {
                    int targetLec = req.getParameter("lecturer_id") != null ? intParam(req, "lecturer_id") : lecId;
                    write(resp, 200, Map.of("success", true, "feedback", lecturerDAO.getFeedback(targetLec)));
                } else if (!requireRole(resp, role, userId, "STUDENT")) return;
                else {
                    String err = portalDAO.submitFeedback(userId, intParam(req, "appointment_id"), intParam(req, "rating"), req.getParameter("comment"));
                    writeResult(resp, err, "Thank you! Feedback submitted.", 400);
                }
            } else if (uri.startsWith("/api/admin")) {
                if (!requireRole(resp, role, userId, "ADMIN")) return;
                if (!isPost) write(resp, 200, portalDAO.getAdminOverview());
                else handleAdminPost(req, resp, userId);
            } else {
                write(resp, 404, Map.of("success", false, "message", "Endpoint not found."));
            }
        } catch (IllegalArgumentException e) {
            write(resp, 400, Map.of("success", false, "message", "Invalid numeric parameter."));
        } catch (SQLException e) {
            write(resp, 500, Map.of("success", false, "message", "Database error: " + e.getMessage()));
        }
    }

    private void handleTimetablePost(HttpServletRequest req, HttpServletResponse resp, int lecId) throws SQLException, IOException {
        String act = req.getParameter("action");
        if ("delete".equalsIgnoreCase(act)) {
            boolean ok = lecturerDAO.deleteSlot(lecId, intParam(req, "id"));
            write(resp, ok ? 200 : 404, Map.of("success", ok, "message", ok ? "Slot deleted." : "Slot not found."));
            return;
        }
        String err = lecturerDAO.saveSlot(lecId, intParam(req, "id"), req.getParameter("day_of_week"),
            req.getParameter("start_time"), req.getParameter("end_time"), req.getParameter("slot_status"),
            req.getParameter("title"), req.getParameter("room_number"));
        writeResult(resp, err, "Timetable slot saved.", 400);
    }

    private void handleAppointmentPost(HttpServletRequest req, HttpServletResponse resp, String role, int userId, int lecId) throws SQLException, IOException {
        String act = req.getParameter("action");
        if ("book".equalsIgnoreCase(act)) {
            if (!"STUDENT".equals(role)) { write(resp, 403, Map.of("success", false, "message", "Only students can book appointments.")); return; }
            String err = portalDAO.bookAppointment(userId, intParam(req, "lecturer_id"), intParam(req, "slot_id"),
                req.getParameter("appointment_date"), req.getParameter("start_time"), req.getParameter("end_time"), req.getParameter("reason"));
            int code = err != null && err.contains("already booked") ? 409 : 400;
            writeResult(resp, err, "Appointment request submitted!", code);
            return;
        }
        String err = portalDAO.updateAppointment(role, userId, lecId, intParam(req, "id"), act,
            req.getParameter("appointment_date"), req.getParameter("start_time"), req.getParameter("end_time"), req.getParameter("lecturer_note"));
        int code = err != null && err.contains("already booked") ? 409 : 400;
        writeResult(resp, err, "Appointment updated successfully.", code);
    }

    private void handleAdminPost(HttpServletRequest req, HttpServletResponse resp, int adminId) throws SQLException, IOException {
        String act = req.getParameter("action");
        switch (act == null ? "" : act.toLowerCase()) {
            case "save_lecturer" -> writeResult(resp, portalDAO.saveLecturer(intParam(req, "id"), req.getParameter("name"),
                req.getParameter("email"), req.getParameter("password"), req.getParameter("department"),
                req.getParameter("subject"), req.getParameter("room_number"), req.getParameter("status")), "Lecturer saved.", 400);
            case "delete_lecturer" -> {
                boolean ok = portalDAO.deleteLecturer(intParam(req, "id"));
                write(resp, ok ? 200 : 404, Map.of("success", ok, "message", ok ? "Lecturer deleted." : "Lecturer not found."));
            }
            case "save_user" -> writeResult(resp, portalDAO.saveUser(adminId, intParam(req, "id"), req.getParameter("name"),
                req.getParameter("email"), req.getParameter("password"), req.getParameter("role"), req.getParameter("department"),
                !"0".equals(req.getParameter("is_active")) && !"false".equalsIgnoreCase(req.getParameter("is_active"))), "User saved.", 400);
            case "delete_user" -> writeResult(resp, portalDAO.deleteUser(adminId, intParam(req, "id")), "User deleted.", 400);
            default -> write(resp, 400, Map.of("success", false, "message", "Unknown admin action."));
        }
    }

    private boolean requireAuth(HttpServletResponse resp, int userId) throws IOException {
        if (userId > 0) return true;
        write(resp, 401, Map.of("success", false, "message", "Please sign in to continue."));
        return false;
    }

    private boolean requireRole(HttpServletResponse resp, String role, int userId, String required) throws IOException {
        if (!requireAuth(resp, userId)) return false;
        if (required.equals(role)) return true;
        write(resp, 403, Map.of("success", false, "message", "Access denied. Requires " + required + " role."));
        return false;
    }

    private void writeResult(HttpServletResponse resp, String err, String okMsg, int errStatus) throws IOException {
        write(resp, err == null ? 200 : errStatus, Map.of("success", err == null, "message", err == null ? okMsg : err));
    }

    private void write(HttpServletResponse resp, int status, Object body) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(gson.toJson(body));
    }

    private int intParam(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return (v == null || v.isBlank()) ? 0 : Integer.parseInt(v.trim());
    }
}
