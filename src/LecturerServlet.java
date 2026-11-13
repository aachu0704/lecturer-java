import com.google.gson.Gson;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

/**
 * Servlet handling lecturer listing, filtering, and availability status updates.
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
        Map<String, Object> out = new HashMap<>();

        try {
            if ("/departments".equalsIgnoreCase(p) || "departments".equalsIgnoreCase(req.getParameter("action"))) {
                out.put("success", true);
                out.put("departments", dao.getDepartments());
            } else {
                List<Lecturer> list = dao.getAll(req.getParameter("search"), req.getParameter("department"), req.getParameter("status"));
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
        HttpSession session = req.getSession(false);

        if (session == null || session.getAttribute("lecturerId") == null) {
            resp.setStatus(401);
            out.put("success", false);
            out.put("message", "Authentication required to update status.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        int id = (Integer) session.getAttribute("lecturerId");
        String status = req.getParameter("status");
        if (status == null || !VALID.contains(status.trim().toUpperCase())) {
            resp.setStatus(400);
            out.put("success", false);
            out.put("message", "Invalid status. Must be AVAILABLE, BUSY, or ABSENT.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        try {
            boolean ok = dao.updateStatus(id, status.trim().toUpperCase(), req.getParameter("message"), req.getParameter("room_number"));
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
