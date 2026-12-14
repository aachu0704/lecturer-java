import com.google.gson.Gson;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

/**
 * Role-based authentication servlet (Admin, Lecturer, Student) + Student signup.
 */
@WebServlet(urlPatterns = {"/api/auth/*", "/auth"})
public class AuthServlet extends HttpServlet {
    private final PortalDAO portalDAO = new PortalDAO();
    private final LecturerDAO lecturerDAO = new LecturerDAO();
    private final Gson gson = new Gson();

    @Override
    public void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        Map<String, Object> out = new HashMap<>();
        HttpSession s = req.getSession(false);
        if (s != null && s.getAttribute("userId") != null) {
            try {
                Map<String, Object> u = DBConnection.queryOne(
                    "SELECT id, name, email, role, department, is_active FROM users WHERE id = ?", s.getAttribute("userId"));
                if (u != null && PortalDAO.asBool(u.get("isActive"))) {
                    out.put("authenticated", true);
                    out.put("role", u.get("role"));
                    out.put("user", u);
                    if ("LECTURER".equals(u.get("role"))) {
                        out.put("lecturer", lecturerDAO.getByUserId(PortalDAO.asInt(u.get("id"))));
                    }
                } else {
                    s.invalidate();
                    out.put("authenticated", false);
                }
            } catch (SQLException e) {
                resp.setStatus(500);
                out.put("authenticated", false);
                out.put("message", "Database error: " + e.getMessage());
            }
        } else {
            out.put("authenticated", false);
        }
        resp.getWriter().write(gson.toJson(out));
    }

    @Override
    public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        String path = req.getPathInfo() != null ? req.getPathInfo() : "";
        String action = req.getParameter("action");
        Map<String, Object> out = new HashMap<>();

        if ("/logout".equalsIgnoreCase(path) || "logout".equalsIgnoreCase(action)) {
            HttpSession s = req.getSession(false);
            if (s != null) s.invalidate();
            out.put("success", true);
            out.put("message", "Logged out successfully.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        String email = req.getParameter("email");
        String password = req.getParameter("password");
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            resp.setStatus(400);
            out.put("success", false);
            out.put("message", "Email and password are required.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        try {
            if ("register".equalsIgnoreCase(action) || "/register".equalsIgnoreCase(path)) {
                String err = portalDAO.registerStudent(req.getParameter("name"), email, password, req.getParameter("department"));
                if (err != null) {
                    resp.setStatus(400);
                    out.put("success", false);
                    out.put("message", err);
                    resp.getWriter().write(gson.toJson(out));
                    return;
                }
            }

            Map<String, Object> u = portalDAO.authenticate(email, password);
            if (u != null) {
                HttpSession s = req.getSession(true);
                s.setAttribute("userId", PortalDAO.asInt(u.get("id")));
                s.setAttribute("role", u.get("role"));
                s.setAttribute("userName", u.get("name"));
                if ("LECTURER".equals(u.get("role")) && u.get("lecturer") instanceof Map<?, ?> lec) {
                    s.setAttribute("lecturerId", PortalDAO.asInt(lec.get("id")));
                }
                out.put("success", true);
                out.put("message", "Authentication successful.");
                out.put("role", u.get("role"));
                out.put("user", u);
                if (u.containsKey("lecturer")) out.put("lecturer", u.get("lecturer"));
            } else {
                resp.setStatus(401);
                out.put("success", false);
                out.put("message", "Invalid email, password, or inactive account.");
            }
        } catch (SQLException e) {
            resp.setStatus(500);
            out.put("success", false);
            out.put("message", "Database connection failed. Please check MySQL.");
        }
        resp.getWriter().write(gson.toJson(out));
    }
}
