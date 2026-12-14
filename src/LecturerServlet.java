import com.google.gson.Gson;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

/**
 * Servlet for lecturer listing, department filtering, lecturer details, and status updates.
 */
@WebServlet(urlPatterns = {"/api/lecturers/*", "/lecturers"})
public class LecturerServlet extends HttpServlet {
    private final LecturerDAO dao = new LecturerDAO();
    private final Gson gson = new Gson();
    private static final Set<String> VALID = Set.of("AVAILABLE", "BUSY", "ABSENT");

    @Override
    public void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        String p = req.getPathInfo() != null ? req.getPathInfo() : "";
        String action = req.getParameter("action");
        Map<String, Object> out = new HashMap<>();

        try {
            if ("/departments".equalsIgnoreCase(p) || "departments".equalsIgnoreCase(action)) {
                out.put("success", true);
                out.put("departments", dao.getDepartments());
            } else if ("details".equalsIgnoreCase(action)) {
                int id = PortalDAO.asInt(req.getParameter("id"));
                Map<String, Object> lec = dao.getById(id);
                if (lec == null) {
                    resp.setStatus(404);
                    out.put("success", false);
                    out.put("message", "Lecturer not found.");
                } else {
                    out.put("success", true);
                    out.put("lecturer", lec);
                    out.put("timetable", dao.getTimetable(id));
                    out.put("feedback", dao.getFeedback(id));
                    out.put("bookedSlots", dao.getBookedSlots(id, req.getParameter("date")));
                }
            } else {
                List<Map<String, Object>> list = dao.getAll(
                    req.getParameter("search"), req.getParameter("department"), req.getParameter("status"));
                out.put("success", true);
                out.put("lecturers", list);
                out.put("count", list.size());
            }
        } catch (SQLException e) {
            resp.setStatus(500);
            out.put("success", false);
            out.put("message", "Database connection error. Ensure MySQL is running.");
        }
        resp.getWriter().write(gson.toJson(out));
    }

    @Override
    public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        Map<String, Object> out = new HashMap<>();
        HttpSession s = req.getSession(false);

        if (s == null || s.getAttribute("userId") == null) {
            resp.setStatus(401);
            out.put("success", false);
            out.put("message", "Authentication required to update status.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }
        if (!"LECTURER".equals(s.getAttribute("role")) || s.getAttribute("lecturerId") == null) {
            resp.setStatus(403);
            out.put("success", false);
            out.put("message", "Only lecturers can update availability status.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        int id = PortalDAO.asInt(s.getAttribute("lecturerId"));
        String status = req.getParameter("status");
        String room = req.getParameter("room_number");
        if (status == null || !VALID.contains(status.trim().toUpperCase()) || room == null || room.isBlank()) {
            resp.setStatus(400);
            out.put("success", false);
            out.put("message", "Valid status (AVAILABLE, BUSY, ABSENT) and room number are required.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        try {
            boolean ok = dao.updateStatus(id, status.trim().toUpperCase(), req.getParameter("message"), room);
            out.put("success", ok);
            out.put("message", ok ? "Status updated successfully." : "Lecturer not found.");
            if (ok) out.put("lecturer", dao.getById(id));
        } catch (SQLException e) {
            resp.setStatus(500);
            out.put("success", false);
            out.put("message", "Database error: " + e.getMessage());
        }
        resp.getWriter().write(gson.toJson(out));
    }
}
