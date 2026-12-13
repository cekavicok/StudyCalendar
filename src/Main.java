import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import handlers.FocusSessionHandler;
import handlers.LoginHandler;
import handlers.StudyDayHandler;
import services.FocusSessionService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length > 1) {
            System.err.println("Expected one argument: port number");
            System.exit(1);
        }

        int port = args.length == 1 ? Integer.parseInt(args[0]) : 8080;
        long userId = configuredUserId();
        Path database = Path.of("db", "studycalendar.sqlite");
        if (!Files.isRegularFile(database)) {
            throw new IOException("SQLite database not found: " + database);
        }
        String jdbcUrl = "jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=rw";

        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        LoginHandler login = new LoginHandler(jdbcUrl, userId,
                Files.readAllBytes(Path.of("front", "login.html")));
        server.createContext("/login", login);
        server.createContext("/logout", login::signOut);
        serveFile(server, "/", Path.of("front", "index.html"), "text/html; charset=UTF-8", login);
        serveFile(server, "/script.js", Path.of("front", "script.js"), "text/javascript; charset=UTF-8", login);
        server.createContext("/api/studyday", requireSignIn(login, new StudyDayHandler(jdbcUrl, userId)));
        FocusSessionService focusSessions = new FocusSessionService(jdbcUrl);
        server.createContext("/api/session/", requireSignIn(login, new FocusSessionHandler(focusSessions, userId)));
        server.start();
        System.out.println("StudyCalendar is running at http://localhost:" + server.getAddress().getPort());
    }


    private static HttpHandler requireSignIn(LoginHandler login, HttpHandler handler) {
        return exchange -> {
            if (!login.isSignedIn(exchange)) {
                try (exchange) {
                    exchange.getResponseHeaders().set("Cache-Control", "no-store");
                    exchange.sendResponseHeaders(401, -1);
                }
                return;
            }
            handler.handle(exchange);
        };
    }


    private static long configuredUserId() {
        try {
            long userId = Long.parseLong(System.getenv("STUDYCALENDAR_USER_ID"));
            if (userId > 0) {
                return userId;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Set STUDYCALENDAR_USER_ID to a positive Users.Id.");
        }
        throw new IllegalArgumentException("Set STUDYCALENDAR_USER_ID to a positive Users.Id.");
    }

    private static void serveFile(HttpServer server, String route, Path file, String contentType,
                                  LoginHandler login) throws IOException {
        byte[] content = Files.readAllBytes(file);
        server.createContext(route, exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                if (!exchange.getRequestURI().getPath().equals(route)) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }

                if (!login.isSignedIn(exchange)) {
                    if (route.equals("/")) {
                        exchange.getResponseHeaders().set("Location", "/login");
                        exchange.sendResponseHeaders(303, -1);
                    } else {
                        exchange.sendResponseHeaders(401, -1);
                    }
                    return;
                }

                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(200, content.length);
                exchange.getResponseBody().write(content);
            }
        });
    }
}
