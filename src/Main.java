import com.sun.net.httpserver.HttpServer;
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

        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        serveFile(server, "/", Path.of("front", "index.html"), "text/html; charset=UTF-8");
        serveFile(server, "/script.js", Path.of("front", "script.js"), "text/javascript; charset=UTF-8");
        server.start();
        System.out.println("StudyCalendar is running at http://localhost:" + server.getAddress().getPort());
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
