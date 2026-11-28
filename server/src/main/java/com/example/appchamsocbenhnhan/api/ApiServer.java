package com.example.appchamsocbenhnhan.api;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.SessionUser;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.service.AuthService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class ApiServer {

    public static final int MAX_LOGIN_ATTEMPTS_PER_IP = 10;

    public static final int LOGIN_BLOCK_SECONDS = 300;

    private final TokenStore tokens = new TokenStore();
    private final AuthService auth = new AuthService();
    private final PatientService patients = new PatientService();
    private final ShiftExecutionService execution = new ShiftExecutionService();

    private final Map<String, AtomicInteger> loginFails = new ConcurrentHashMap<>();
    private final Map<String, Instant> blockedUntil = new ConcurrentHashMap<>();

    private HttpServer server;
    private int port;

    public TokenStore tokens() {
        return tokens;
    }

    public int port() {
        return port;
    }

    public void start(int requestedPort) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", requestedPort), 0);
        port = server.getAddress().getPort();

        server.createContext("/auth/login", this::handleLogin);
        server.createContext("/auth/logout", ex -> guarded(ex, this::handleLogout));
        server.createContext("/auth/me", ex -> guarded(ex, this::handleMe));
        server.createContext("/patients", ex -> guarded(ex, this::handlePatients));
        server.createContext("/admin/users", ex -> guarded(ex, this::handleAdminUsers));
        server.createContext("/my/shifts", ex -> guarded(ex, this::handleMyShifts));

        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private void guarded(HttpExchange ex, Handler h) throws IOException {
        String token = bearerToken(ex);
        SessionUser user = tokens.resolve(token);
        if (user == null) {

            send(ex, 401, Json.obj("error", "Phiên đăng nhập không hợp lệ hoặc đã kết thúc."));
            return;
        }
        tokens.touch(token);
        Session.beginRequest(user);
        try {
            h.handle(ex, user, token);
        } catch (AppException e) {
            send(ex, statusOf(e.code()), Json.obj("error", e.getMessage(),
                    "code", e.code().name()));
        } catch (RuntimeException e) {

            send(ex, 500, Json.obj("error", "Đã xảy ra lỗi ngoài dự kiến."));
        } finally {
            Session.endRequest();
        }
    }

    private interface Handler {
        void handle(HttpExchange ex, SessionUser user, String token) throws IOException;
    }

    private boolean requireRole(HttpExchange ex, SessionUser user, RoleCode... allowed)
            throws IOException {
        for (RoleCode r : allowed) {
            if (user.hasRole(r)) {
                return true;
            }
        }
        send(ex, 403, Json.obj("error", "Bạn không có quyền thực hiện thao tác này."));
        return false;
    }

    private void handleLogin(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 405, Json.obj("error", "Chỉ nhận phương thức POST."));
            return;
        }
        String ip = callerIp(ex);
        if (isBlocked(ip)) {
            send(ex, 429, Json.obj("error",
                    "Đã thử đăng nhập sai quá nhiều lần. Vui lòng chờ vài phút."));
            return;
        }

        Map<String, String> body = Json.parse(readBody(ex));
        String username = body.get("username");
        String password = body.get("password");

        try {

            SessionUser u = auth.login(username, password);
            Session.clear();

            loginFails.remove(ip);
            String token = tokens.issue(u);

            send(ex, 200, Json.obj(
                    "token", token,
                    "userId", u.userId,
                    "username", u.username,
                    "fullName", u.fullName,
                    "roles", String.join(",", rolesCsv(u)),
                    "expiresInSeconds", TokenStore.TTL.getSeconds()));
        } catch (AppException e) {
            countLoginFailure(ip);

            send(ex, 401, Json.obj("error", e.getMessage()));
        }
    }

    private void handleLogout(HttpExchange ex, SessionUser user, String token)
            throws IOException {
        tokens.revoke(token);
        send(ex, 200, Json.obj("ok", true));
    }

    private void handleMe(HttpExchange ex, SessionUser user, String token) throws IOException {
        send(ex, 200, Json.obj(
                "userId", user.userId,
                "username", user.username,
                "fullName", user.fullName,
                "roles", String.join(",", rolesCsv(user))));
    }

    private void handlePatients(HttpExchange ex, SessionUser user, String token)
            throws IOException {
        if (!requireRole(ex, user, RoleCode.COORDINATOR, RoleCode.ADMIN)) {
            return;
        }
        List<Patient> list = patients.search(null, EntityStatus.ACTIVE);
        StringBuilder sb = new StringBuilder("{\"items\":[");
        for (int i = 0; i < list.size(); i++) {
            Patient p = list.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append(Json.obj("patientId", p.patientId,
                    "patientCode", p.patientCode, "fullName", p.fullName));
        }
        send(ex, 200, sb.append("],\"count\":").append(list.size()).append('}').toString());
    }

    private void handleAdminUsers(HttpExchange ex, SessionUser user, String token)
            throws IOException {
        if (!requireRole(ex, user, RoleCode.ADMIN)) {
            return;
        }
        send(ex, 200, Json.obj("ok", true, "note", "Danh sách tài khoản"));
    }

    private void handleMyShifts(HttpExchange ex, SessionUser user, String token)
            throws IOException {
        if (!requireRole(ex, user, RoleCode.CAREGIVER)) {
            return;
        }
        List<Shift> list = execution.myShiftsToday();
        send(ex, 200, Json.obj("count", list.size(), "caregiverId", user.caregiverId));
    }

    private void countLoginFailure(String ip) {
        int n = loginFails.computeIfAbsent(ip, k -> new AtomicInteger()).incrementAndGet();
        if (n >= MAX_LOGIN_ATTEMPTS_PER_IP) {
            blockedUntil.put(ip, Instant.now().plusSeconds(LOGIN_BLOCK_SECONDS));
            loginFails.remove(ip);
        }
    }

    private boolean isBlocked(String ip) {
        Instant until = blockedUntil.get(ip);
        if (until == null) {
            return false;
        }
        if (Instant.now().isAfter(until)) {
            blockedUntil.remove(ip);
            return false;
        }
        return true;
    }

    public void resetRateLimit() {
        loginFails.clear();
        blockedUntil.clear();
    }

    private static String callerIp(HttpExchange ex) {
        return ex.getRemoteAddress() == null
                ? "unknown" : ex.getRemoteAddress().getAddress().getHostAddress();
    }

    private static String bearerToken(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Authorization");
        if (h == null) {
            return null;
        }
        String prefix = "Bearer ";
        return h.regionMatches(true, 0, prefix, 0, prefix.length())
                ? h.substring(prefix.length()).trim() : null;
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;

                if (total > 256 * 1024) {
                    throw new IOException("Noi dung yeu cau qua lon");
                }
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void send(HttpExchange ex, int status, String json) throws IOException {
        byte[] data = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");

        ex.getResponseHeaders().add("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, data.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(data);
        }
    }

    private static int statusOf(ErrorCode code) {
        switch (code) {
            case AUTH:        return 401;
            case PERMISSION:  return 403;
            case VALIDATION:  return 400;
            case BUSINESS_RULE: return 422;
            case CONFLICT:    return 409;
            default:          return 500;
        }
    }

    private static java.util.List<String> rolesCsv(SessionUser u) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (RoleCode r : u.roles()) {
            out.add(r.name());
        }
        return out;
    }
}
