package handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import queries.UserRepository;
import services.PasswordHasher;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;

public final class LoginHandler implements HttpHandler {
    private static final String COOKIE_NAME = "studycalendar_session";
    private static final int SESSION_SECONDS = 28_800;
    private static final int MAX_FORM_BYTES = 4096;
    private final String jdbcUrl;
    private final byte[] loginPage;
    private final UserRepository users = new UserRepository();
    private final PasswordHasher hasher = new PasswordHasher();
    private final SecureRandom random = new SecureRandom();
    private final Map<String, LoginSession> sessions = new ConcurrentHashMap<>();

    public LoginHandler(String jdbcUrl, long configuredUserId, byte[] loginPage) {
        this(jdbcUrl, loginPage);
    }

    public LoginHandler(String jdbcUrl, byte[] loginPage) {
        this.jdbcUrl = jdbcUrl;
        this.loginPage = loginPage;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            if (!exchange.getRequestURI().getPath().equals("/login")) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }

            switch (exchange.getRequestMethod()) {
                case "GET" -> showLogin(exchange);
                case "POST" -> signIn(exchange);
                default -> {
                    exchange.getResponseHeaders().set("Allow", "GET, POST");
                    exchange.sendResponseHeaders(405, -1);
                }
            }
        }
    }

    private void showLogin(HttpExchange exchange) throws IOException {
        if (isSignedIn(exchange)) {
            redirectToCalendar(exchange);
            return;
        }
        sendHtml(exchange, 200, loginPage);
    }

    public boolean isSignedIn(HttpExchange exchange) {
        return signedInUserId(exchange).isPresent();
    }

    public OptionalLong signedInUserId(HttpExchange exchange) {
        String token = sessionToken(exchange);
        LoginSession session = token == null ? null : sessions.get(token);
        return session != null && session.expiresAt().isAfter(Instant.now())
                ? OptionalLong.of(session.userId()) : OptionalLong.empty();
    }

    public void signOut(HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            if (!exchange.getRequestURI().getPath().equals("/logout")) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            if (!exchange.getRequestMethod().equals("POST")) {
                exchange.getResponseHeaders().set("Allow", "POST");
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String token = sessionToken(exchange);
            if (token != null) {
                sessions.remove(token);
            }
            setSessionCookie(exchange, "", 0);
            exchange.getResponseHeaders().set("Location", "/login");
            exchange.sendResponseHeaders(303, -1);
        }
    }

    private static String sessionToken(HttpExchange exchange) {
        String cookies = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookies != null) {
            for (String cookie : cookies.split(";")) {
                String[] pair = cookie.strip().split("=", 2);
                if (pair.length == 2 && pair[0].equals(COOKIE_NAME)) {
                    return pair[1];
                }
            }
        }
        return null;
    }

    private void signIn(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.split(";", 2)[0].strip()
                .equalsIgnoreCase("application/x-www-form-urlencoded")) {
            exchange.sendResponseHeaders(415, -1);
            return;
        }

        byte[] body = exchange.getRequestBody().readNBytes(MAX_FORM_BYTES + 1);
        if (body.length > MAX_FORM_BYTES) {
            exchange.sendResponseHeaders(413, -1);
            return;
        }

        Map<String, String> form;
        try {
            form = decodeForm(body);
        } catch (IllegalArgumentException e) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        String username = form.getOrDefault("username", "");
        String password = form.getOrDefault("password", "");
        UserRepository.AccountCredentials account = null;
        if (!username.isEmpty() && !password.isEmpty()) {
            try (var connection = DriverManager.getConnection(jdbcUrl)) {
                account = users.findByUsername(connection, username).orElse(null);
            } catch (SQLException e) {
                exchange.sendResponseHeaders(500, -1);
                return;
            }
        }
        if (account == null || !hasher.verify(password, account.storedCredential())) {
            sendHtml(exchange, 401, """
                    <!doctype html>
                    <html lang="en">
                    <meta charset="utf-8">
                    <title>Sign-in failed</title>
                    <main>
                        <h1>Username or password is incorrect</h1>
                        <a href="/login">Try again</a>
                    </main>
                    </html>
                    """.getBytes(StandardCharsets.UTF_8));
            return;
        }

        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant now = Instant.now();
        sessions.values().removeIf(session -> !session.expiresAt().isAfter(now));
        sessions.put(token, new LoginSession(account.userId(), now.plusSeconds(SESSION_SECONDS)));
        setSessionCookie(exchange, token, SESSION_SECONDS);
        redirectToCalendar(exchange);
    }

    private static void setSessionCookie(HttpExchange exchange, String token, int maxAge) {
        exchange.getResponseHeaders().set("Set-Cookie", COOKIE_NAME + "=" + token
                + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=" + maxAge);
    }

    private static Map<String, String> decodeForm(byte[] body) {
        Map<String, String> fields = new HashMap<>();
        for (String field : new String(body, StandardCharsets.UTF_8).split("&")) {
            String[] pair = field.split("=", 2);
            if (pair.length != 2) {
                throw new IllegalArgumentException("Expected a form field with a value");
            }
            String name = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
            String value = URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            if (fields.putIfAbsent(name, value) != null) {
                throw new IllegalArgumentException("Duplicate form field");
            }
        }
        return fields;
    }

    private static void redirectToCalendar(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Location", "/");
        exchange.sendResponseHeaders(303, -1);
    }

    private static void sendHtml(HttpExchange exchange, int status, byte[] html) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(status, html.length);
        exchange.getResponseBody().write(html);
    }

    private record LoginSession(long userId, Instant expiresAt) {}
}
