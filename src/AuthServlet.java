import com.google.gson.Gson;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

/**
 * Authentication servlet for lecturer login, logout, and session verification.
 */
@WebServlet(urlPatterns = {"/api/auth/*", "/auth"})
public class AuthServlet extends HttpServlet {
    private final LecturerDAO dao = new LecturerDAO();
    private final Gson gson = new Gson();

    @Override
    public void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json;charset=UTF-8");
        Map<String, Object> out = new HashMap<>();
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("lecturerId") != null) {
            try {
                Lecturer l = dao.getById((Integer) session.getAttribute("lecturerId"));
                if (l != null) {
                    l.setPassword(null);
                    out.put("authenticated", true);
                    out.put("lecturer", l);
                } else {
                    session.invalidate();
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
            HttpSession session = req.getSession(false);
            if (session != null) session.invalidate();
            out.put("success", true);
            out.put("message", "Logged out successfully");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        String email = req.getParameter("email");
        String password = req.getParameter("password");
        if (email == null || email.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            resp.setStatus(400);
            out.put("success", false);
            out.put("message", "Email and password are required.");
            resp.getWriter().write(gson.toJson(out));
            return;
        }

        try {
            Lecturer l = dao.getByEmail(email.trim());
            String hashedInput = LecturerDAO.hashPassword(password);
            if (l != null && l.getPassword() != null && l.getPassword().equalsIgnoreCase(hashedInput)) {
                HttpSession session = req.getSession(true);
                session.setAttribute("lecturerId", l.getId());
                session.setAttribute("lecturerName", l.getName());
                l.setPassword(null);
                out.put("success", true);
                out.put("message", "Login successful");
                out.put("lecturer", l);
            } else {
                resp.setStatus(401);
                out.put("success", false);
                out.put("message", "Invalid email or password.");
            }
        } catch (SQLException e) {
            resp.setStatus(500);
            out.put("success", false);
            out.put("message", "Database connection failed. Please check MySQL.");
        }
        resp.getWriter().write(gson.toJson(out));
    }
}
