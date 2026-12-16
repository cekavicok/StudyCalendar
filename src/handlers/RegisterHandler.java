package handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import services.AccountService;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public final class RegisterHandler implements HttpHandler {
    private static final int MAX_FORM_BYTES = 4096;
    private final String jdbcUrl;
    private final byte[] page;
    private final AccountService accounts = new AccountService();

    public RegisterHandler(String jdbcUrl, byte[] page) {
        this.page = page;
        this.jdbcUrl = jdbcUrl;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var headers = exchange.getResponseHeaders();
            headers.set("Cache-Control", "no-store");
            if (!exchange.getRequestURI().getPath().equals("/register")) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            if (exchange.getRequestMethod().equals("GET")) {
                headers.set("Content-Type", "text/html; charset=UTF-8");
                exchange.sendResponseHeaders(200, page.length);
                exchange.getResponseBody().write(page);
                return;
            }
            if (!exchange.getRequestMethod().equals("POST")) {
                headers.set("Allow", "GET, POST");
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String type = exchange.getRequestHeaders().getFirst("Content-Type");
            if (type == null || !type.split(";", 2)[0].strip().equalsIgnoreCase("application/x-www-form-urlencoded")) {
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
            String username = form.getOrDefault("username", "").strip();
            String firstName = form.getOrDefault("firstName", "").strip();
            String surname = form.getOrDefault("surname", "").strip();
            String password = form.getOrDefault("password", "");
            if (username.isEmpty() || !validName(firstName) || !validName(surname)
                    || password.isEmpty() || !password.equals(form.get("confirmPassword"))) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }

            try (var connection = DriverManager.getConnection(jdbcUrl)) {
                if (accounts.createAccount(connection, username, firstName, surname, password).isEmpty()) {
                    exchange.sendResponseHeaders(409, -1);
                    return;
                }
            } catch (SQLException e) {
                exchange.sendResponseHeaders(500, -1);
                return;
            }
            headers.set("Location", "/login");
            exchange.sendResponseHeaders(303, -1);
        }
    }

    private static boolean validName(String name) {
        return !name.isEmpty() && name.codePointCount(0, name.length()) < 50;
    }

    private static Map<String, String> decodeForm(byte[] body) {
        Map<String, String> fields = new HashMap<>();
        for (String field : new String(body, StandardCharsets.UTF_8).split("&", -1)) {
            String[] pair = field.split("=", 2);
            if (pair.length != 2) throw new IllegalArgumentException("Invalid form field");
            String name = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
            String value = URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            if (fields.putIfAbsent(name, value) != null) throw new IllegalArgumentException("Duplicate field");
        }
        return fields;
    }
}
