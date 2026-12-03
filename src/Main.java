import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length > 1) {
            System.err.println("Expected one argument: port number");
            System.exit(1);
        }

        int port = args.length == 1 ? Integer.parseInt(args[0]) : 8080;

        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        serveFile(server, "/", Path.of("front", "index.html"), "text/html; charset=UTF-8");
        serveFile(server, "/script.js", Path.of("front", "script.js"), "text/javascript; charset=UTF-8");
        server.createContext("/api/studyday", Main::handleStudyDay);
        server.start();
        System.out.println("StudyCalendar is running at http://localhost:" + server.getAddress().getPort());
    }

    private static void handleStudyDay(HttpExchange exchange) throws IOException {
        try (exchange) {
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
            try {
                LocalDate.parse(query.substring("date=".length()));
            } catch (DateTimeParseException e) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }

            // Return an empty description until the study-day lookup is connected.
            byte[] body = "{\"description\":null}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private static void serveFile(HttpServer server, String route, Path file, String contentType) throws IOException {
        byte[] content = Files.readAllBytes(file);
        server.createContext(route, exchange -> {
            try (exchange) {
                if (!exchange.getRequestURI().getPath().equals(route)) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }

                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(200, content.length);
                exchange.getResponseBody().write(content);
            }
        });
    }
}
