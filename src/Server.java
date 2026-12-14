import com.sun.net.httpserver.*;
import javax.servlet.http.*;
import java.io.*;
import java.lang.reflect.Proxy;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

/**
 * Embedded HTTP server routing Servlet APIs, health checks, and static web assets.
 */
public class Server {
    private static final Map<String, Map<String, Object>> SESSIONS = new ConcurrentHashMap<>();
    private static final AuthServlet authServlet = new AuthServlet();
    private static final LecturerServlet lecturerServlet = new LecturerServlet();
    private static final PortalServlet portalServlet = new PortalServlet();

    public static void main(String[] args) throws Exception {
        String pEnv = System.getenv("PORT");
        int port = (pEnv != null && !pEnv.isBlank()) ? Integer.parseInt(pEnv.trim()) : 8080;

        DBConnection.initDatabase();

        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.setExecutor(Executors.newCachedThreadPool());

        server.createContext("/", ex -> {
            String p = ex.getRequestURI().getPath();
            if ("/health".equals(p) || "/api/health".equals(p)) handleHealth(ex);
            else if (p.startsWith("/api/auth") || p.equals("/auth")) handle(ex, authServlet, "/api/auth");
            else if (p.startsWith("/api/lecturers") || p.equals("/lecturers")) handle(ex, lecturerServlet, "/api/lecturers");
            else if (p.startsWith("/api/timetable") || p.startsWith("/api/appointments") ||
                     p.startsWith("/api/notifications") || p.startsWith("/api/feedback") || p.startsWith("/api/admin")) {
                handle(ex, portalServlet, p);
            } else serveStatic(ex, p);
        });

        System.out.println("Lecturer Availability System listening on http://0.0.0.0:" + port + "/");
        server.start();
    }

    private static void handleHealth(HttpExchange ex) throws IOException {
        boolean dbUp = DBConnection.testConnection();
        String query = ex.getRequestURI().getRawQuery();
        boolean strict = query != null && query.contains("strict=true");
        int status = (strict && !dbUp) ? 503 : 200;
        String json = "{\"status\":\"UP\",\"database\":\"" + (dbUp ? "UP" : "DOWN") + "\"}";
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
        ex.sendResponseHeaders(status, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    private static void handle(HttpExchange ex, HttpServlet servlet, String base) throws IOException {
        String path = ex.getRequestURI().getPath();
        String pathInfo = path.length() > base.length() ? path.substring(base.length()) : "";
        Map<String, String> params = parseParams(ex);

        String sid = extractCookie(ex.getRequestHeaders().getFirst("Cookie"), "JSESSIONID");
        final String[] activeSid = { (sid != null && SESSIONS.containsKey(sid)) ? sid : null };
        final boolean[] created = { false };

        HttpServletRequest req = (HttpServletRequest) Proxy.newProxyInstance(
            HttpServletRequest.class.getClassLoader(), new Class<?>[]{HttpServletRequest.class},
            (pr, m, a) -> switch (m.getName()) {
                case "getMethod" -> ex.getRequestMethod();
                case "getParameter" -> params.get(a[0]);
                case "getPathInfo" -> pathInfo;
                case "getRequestURI" -> path;
                case "getSession" -> {
                    boolean create = a == null || a.length == 0 || Boolean.TRUE.equals(a[0]);
                    if (activeSid[0] == null || !SESSIONS.containsKey(activeSid[0])) {
                        if (!create) yield null;
                        activeSid[0] = UUID.randomUUID().toString();
                        SESSIONS.put(activeSid[0], new ConcurrentHashMap<>());
                        created[0] = true;
                    }
                    yield sessionProxy(activeSid[0]);
                }
                default -> null;
            }
        );

        StringWriter out = new StringWriter();
        int[] status = {200};
        String[] ctype = {"application/json;charset=UTF-8"};

        HttpServletResponse resp = (HttpServletResponse) Proxy.newProxyInstance(
            HttpServletResponse.class.getClassLoader(), new Class<?>[]{HttpServletResponse.class},
            (pr, m, a) -> {
                if ("setStatus".equals(m.getName())) status[0] = (int) a[0];
                if ("setContentType".equals(m.getName())) ctype[0] = (String) a[0];
                if ("getWriter".equals(m.getName())) return new PrintWriter(out);
                return null;
            }
        );

        try { servlet.service(req, resp); }
        catch (Exception e) { status[0] = 500; out.write("{\"success\":false,\"message\":\"Server Error: " + e.getMessage() + "\"}"); }

        byte[] b = out.toString().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", ctype[0]);
        if (created[0]) ex.getResponseHeaders().set("Set-Cookie", "JSESSIONID=" + activeSid[0] + "; Path=/; HttpOnly");
        ex.sendResponseHeaders(status[0], b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    private static HttpSession sessionProxy(String sid) {
        Map<String, Object> sData = SESSIONS.get(sid);
        return (HttpSession) Proxy.newProxyInstance(
            HttpSession.class.getClassLoader(), new Class<?>[]{HttpSession.class},
            (pr, m, a) -> switch (m.getName()) {
                case "getAttribute" -> sData.get(a[0]);
                case "setAttribute" -> { sData.put((String) a[0], a[1]); yield null; }
                case "removeAttribute" -> { sData.remove(a[0]); yield null; }
                case "invalidate" -> { SESSIONS.remove(sid); sData.clear(); yield null; }
                case "getId" -> sid;
                default -> null;
            }
        );
    }

    private static void serveStatic(HttpExchange ex, String p) throws IOException {
        if (p == null || p.equals("/") || p.isEmpty()) p = "/index.html";
        if (p.contains("..")) { ex.sendResponseHeaders(403, -1); return; }
        File f = new File("web" + p).exists() ? new File("web" + p) : new File("lecturer-java/web" + p);
        if (!f.exists() || f.isDirectory()) {
            byte[] err = "<h1>404 Not Found</h1>".getBytes();
            ex.sendResponseHeaders(404, err.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(err); }
            return;
        }
        String mime = p.endsWith(".css") ? "text/css" : p.endsWith(".js") ? "application/javascript" : "text/html";
        byte[] b = Files.readAllBytes(f.toPath());
        ex.getResponseHeaders().set("Content-Type", mime + ";charset=UTF-8");
        ex.sendResponseHeaders(200, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }

    private static Map<String, String> parseParams(HttpExchange ex) throws IOException {
        Map<String, String> map = new HashMap<>();
        if (ex.getRequestURI().getRawQuery() != null) parsePairs(ex.getRequestURI().getRawQuery(), map);
        if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            parsePairs(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), map);
        }
        return map;
    }

    private static void parsePairs(String str, Map<String, String> map) {
        for (String pair : str.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) map.put(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                                URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
        }
    }

    private static String extractCookie(String h, String name) {
        if (h == null) return null;
        for (String c : h.split(";")) {
            String[] p = c.trim().split("=");
            if (p.length >= 2 && p[0].equalsIgnoreCase(name)) return p[1];
        }
        return null;
    }
}
