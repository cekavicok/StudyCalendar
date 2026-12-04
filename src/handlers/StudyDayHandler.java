package handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import queries.StudyDayRepository;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

public final class StudyDayHandler implements HttpHandler {
    private static final int MAX_BODY_BYTES = 16_384;
    private static final Pattern DESCRIPTION_JSON = Pattern.compile(
            "[ \\t\\r\\n]*\\{[ \\t\\r\\n]*\"description\"[ \\t\\r\\n]*:[ \\t\\r\\n]*"
            + "\"((?:[^\"\\\\\\x00-\\x1f]|\\\\(?:[\"\\\\/bfnrt]|u[0-9a-fA-F]{4}))*+)\"[ \\t\\r\\n]*\\}[ \\t\\r\\n]*");
    private static final Pattern JSON_ESCAPE = Pattern.compile("\\\\(u[0-9a-fA-F]{4}|.)");
    private final String jdbcUrl;
    private final long userId;
    private final StudyDayRepository repository = new StudyDayRepository();

    public StudyDayHandler(String jdbcUrl, long userId) {
        this.jdbcUrl = jdbcUrl;
        this.userId = userId;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            if (!exchange.getRequestURI().getPath().equals("/api/studyday")) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            String method = exchange.getRequestMethod();
            if (!method.equals("GET") && !method.equals("PUT")) {
                exchange.getResponseHeaders().set("Allow", "GET, PUT");
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String query = exchange.getRequestURI().getRawQuery();
            if (query == null || !query.matches("date=[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }

            LocalDate date;
            try {
                date = LocalDate.parse(query.substring("date=".length()));
            } catch (DateTimeParseException e) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }

            if (method.equals("PUT")) {
                saveDescription(exchange, date);
                return;
            }

            String description;
            try (var connection = DriverManager.getConnection(jdbcUrl)) {
                description = repository.findDescription(connection, userId, date);
            } catch (SQLException e) {
                exchange.sendResponseHeaders(500, -1);
                return;
            }

            String json = "{\"description\":" + jsonString(description) + "}";
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private void saveDescription(HttpExchange exchange, LocalDate date) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.split(";", 2)[0].strip().equalsIgnoreCase("application/json")) {
            exchange.sendResponseHeaders(415, -1);
            return;
        }

        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            exchange.sendResponseHeaders(413, -1);
            return;
        }

        String json;
        try {
            json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
        } catch (CharacterCodingException e) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }
        var match = DESCRIPTION_JSON.matcher(json);
        if (!match.matches()) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }
        String description = decodeJsonString(match.group(1));
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(description)) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        try (var connection = DriverManager.getConnection(jdbcUrl)) {
            repository.saveDescription(connection, userId, date, description);
        } catch (SQLException e) {
            exchange.sendResponseHeaders(500, -1);
            return;
        }
        exchange.sendResponseHeaders(204, -1);
    }

    private static String decodeJsonString(String value) {
        var escapes = JSON_ESCAPE.matcher(value);
        StringBuilder decoded = new StringBuilder();
        while (escapes.find()) {
            String escape = escapes.group(1);
            char character = switch (escape.charAt(0)) {
                case 'b' -> '\b';
                case 'f' -> '\f';
                case 'n' -> '\n';
                case 'r' -> '\r';
                case 't' -> '\t';
                case 'u' -> (char) Integer.parseInt(escape.substring(1), 16);
                default -> escape.charAt(0);
            };
            escapes.appendReplacement(decoded, java.util.regex.Matcher.quoteReplacement(String.valueOf(character)));
        }
        return escapes.appendTail(decoded).toString();
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "null";
        }

        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                default -> {
                    if (character < 0x20) {
                        json.append(String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
                }
            }
        }
        return json.append('"').toString();
    }
}
