import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import handlers.FocusSessionHandler;
import handlers.LoginHandler;
import handlers.RegisterHandler;
import handlers.StudyDayHandler;
import handlers.StudyJournalHandler;
import services.FocusSessionService;
import services.StudyJournalService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.function.LongFunction;

public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length > 1) {
            System.err.println("Expected one argument: port number");
            System.exit(1);
        }

        int port = args.length == 1 ? Integer.parseInt(args[0]) : 8080;
        Path database = Path.of("db", "studycalendar.sqlite");
        if (!Files.isRegularFile(database)) {
            throw new IOException("SQLite database not found: " + database);
        }
        String jdbcUrl = "jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=rw";

        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        LoginHandler login = new LoginHandler(jdbcUrl,
                Files.readAllBytes(Path.of("front", "login.html")));
        server.createContext("/login", login);
        server.createContext("/register", new RegisterHandler(jdbcUrl,
                Files.readAllBytes(Path.of("front", "register.html"))));
        server.createContext("/logout", login::signOut);
        String calendar = Files.readString(Path.of("front", "index.html"))
                .replace("{{SERVER_TIME_ZONE}}", ZoneId.systemDefault().normalized().getId());
        serveFile(server, "/", calendar.getBytes(StandardCharsets.UTF_8), "text/html; charset=UTF-8", login);
        serveFile(server, "/script.js", Files.readAllBytes(Path.of("front", "script.js")),
                "text/javascript; charset=UTF-8", login);
        server.createContext("/api/studyday", requireSignIn(login, userId -> new StudyDayHandler(jdbcUrl, userId)));
        FocusSessionService focusSessions = new FocusSessionService(jdbcUrl);
        server.createContext("/api/session/", requireSignIn(login, userId -> new FocusSessionHandler(focusSessions, userId)));
        StudyJournalService journal = new StudyJournalService(jdbcUrl);
        HttpHandler journalHandler = requireSignIn(login, userId -> new StudyJournalHandler(journal, userId));
        server.createContext("/api/journal/day", journalHandler);
        server.createContext("/api/journal/note", journalHandler);
        server.createContext("/api/journal/totals", journalHandler);
        server.start();
        System.out.println("StudyCalendar is running at http://localhost:" + server.getAddress().getPort());
    }


    private static HttpHandler requireSignIn(LoginHandler login, LongFunction<HttpHandler> handlerForUser) {
        return exchange -> {
            var userId = login.signedInUserId(exchange);
            if (userId.isEmpty()) {
                try (exchange) {
                    exchange.getResponseHeaders().set("Cache-Control", "no-store");
                    exchange.sendResponseHeaders(401, -1);
                }
                return;
            }
            handlerForUser.apply(userId.getAsLong()).handle(exchange);
        };
    }


    private static void serveFile(HttpServer server, String route, byte[] content, String contentType,
                                  LoginHandler login) {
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
