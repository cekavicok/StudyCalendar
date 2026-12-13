package handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import services.FocusSessionService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Locale;
import java.util.regex.Pattern;

public final class FocusSessionHandler implements HttpHandler {
    private static final int MAX_BODY_BYTES = 1024;
    private static final String JSON_WHITESPACE = "[ \\t\\r\\n]*";
    private static final Pattern START_BODY = Pattern.compile(
            JSON_WHITESPACE + "\\{" + JSON_WHITESPACE
            + "(?:\"durationMinutes\"" + JSON_WHITESPACE + ":" + JSON_WHITESPACE
            + "(-?(?:0|[1-9][0-9]*))" + JSON_WHITESPACE + ")?\\}" + JSON_WHITESPACE);
    private static final Pattern STOP_QUERY = Pattern.compile("sessionId=([1-9][0-9]*)");

    private final FocusSessionService service;
    private final long userId;

    public FocusSessionHandler(FocusSessionService service, long userId) {
        this.service = service;
        this.userId = userId;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            try {
                switch (exchange.getRequestURI().getPath()) {
                    case "/api/session/start" -> {
                        if (allowsMethod(exchange, "POST")) start(exchange);
                    }
                    case "/api/session/active" -> {
                        if (allowsMethod(exchange, "GET")) findActive(exchange);
                    }
                    case "/api/session/stop" -> {
                        if (allowsMethod(exchange, "POST")) stop(exchange);
                    }
                    default -> exchange.sendResponseHeaders(404, -1);
                }
            } catch (SQLException e) {
                exchange.sendResponseHeaders(500, -1);
            }
        }
    }

    private void start(HttpExchange exchange) throws IOException, SQLException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            exchange.sendResponseHeaders(413, -1);
            return;
        }
        if (body.length > 0 && !hasJsonContentType(exchange)) {
            exchange.sendResponseHeaders(415, -1);
            return;
        }

        FocusSessionService.StartedSession session;
        try {
            session = service.start(userId, readDuration(body)).orElse(null);
        } catch (IllegalArgumentException e) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }
        if (session == null) {
            exchange.sendResponseHeaders(409, -1);
            return;
        }
        sendSession(exchange, 201, session);
    }

    private void findActive(HttpExchange exchange) throws IOException, SQLException {
        var session = service.findActive(userId);
        if (session.isEmpty()) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }
        sendSession(exchange, 200, session.get());
    }

    private void stop(HttpExchange exchange) throws IOException, SQLException {
        String query = exchange.getRequestURI().getRawQuery();
        var match = STOP_QUERY.matcher(query == null ? "" : query);
        if (!match.matches()) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        long sessionId;
        try {
            sessionId = Long.parseLong(match.group(1));
        } catch (NumberFormatException e) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        var completedAt = service.stop(userId, sessionId);
        if (completedAt.isEmpty()) {
            exchange.sendResponseHeaders(404, -1);
            return;
        }
        sendJson(exchange, 200, "{\"completedAt\":" + completedAt.getAsLong() + "}");
    }

    private static boolean allowsMethod(HttpExchange exchange, String method) throws IOException {
        if (exchange.getRequestMethod().equals(method)) return true;
        exchange.getResponseHeaders().set("Allow", method);
        exchange.sendResponseHeaders(405, -1);
        return false;
    }

    private static void sendSession(HttpExchange exchange, int status, FocusSessionService.StartedSession session)
            throws IOException {
        sendJson(exchange, status, String.format(Locale.ROOT, "{\"id\":%d,\"startedAt\":%d,\"plannedEndAt\":%d}",
                session.id(), session.startedAt(), session.plannedEndAt()));
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] response = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, response.length);
        exchange.getResponseBody().write(response);
    }

    private static boolean hasJsonContentType(HttpExchange exchange) {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        return contentType != null && contentType.split(";", 2)[0].strip().equalsIgnoreCase("application/json");
    }

    private static Integer readDuration(byte[] body) {
        if (body.length == 0) return null;

        var match = START_BODY.matcher(new String(body, StandardCharsets.UTF_8));
        if (!match.matches()) {
            throw new IllegalArgumentException("Expected a JSON object with an optional integer durationMinutes");
        }
        String duration = match.group(1);
        return duration == null ? null : Integer.valueOf(duration);
    }
}
