package handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import queries.StudyDayRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public final class StudyDayHandler implements HttpHandler {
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
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.getResponseHeaders().set("Allow", "GET");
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
