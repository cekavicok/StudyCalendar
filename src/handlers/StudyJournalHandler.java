package handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import services.StudyJournalService;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.StringJoiner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class StudyJournalHandler implements HttpHandler {
    private static final int MAX_NOTE_BODY_BYTES = 8192;
    private static final int MAX_TOTALS_DAYS = 366;
    private static final Pattern TOTALS_QUERY = Pattern.compile(
            "start=([0-9]{4}-[0-9]{2}-[0-9]{2})&end=([0-9]{4}-[0-9]{2}-[0-9]{2})");
    private static final Pattern NOTE_JSON = Pattern.compile(
            "[ \\t\\r\\n]*\\{[ \\t\\r\\n]*\"note\"[ \\t\\r\\n]*:[ \\t\\r\\n]*"
            + "\"((?:[^\"\\\\\\x00-\\x1f]|\\\\(?:[\"\\\\/bfnrt]|u[0-9a-fA-F]{4}))*+)\"[ \\t\\r\\n]*\\}[ \\t\\r\\n]*");
    private static final Pattern JSON_ESCAPE = Pattern.compile("\\\\(u[0-9a-fA-F]{4}|.)");
    private final StudyJournalService journal;
    private final long userId;

    public StudyJournalHandler(StudyJournalService journal, long userId) {
        this.journal = journal;
        this.userId = userId;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            switch (exchange.getRequestURI().getPath()) {
                case "/api/journal/day" -> {
                    if (allowsMethod(exchange, "GET")) getDay(exchange);
                }
                case "/api/journal/totals" -> {
                    if (allowsMethod(exchange, "GET")) getTotals(exchange);
                }
                case "/api/journal/note" -> {
                    if (allowsMethod(exchange, "PUT")) saveNote(exchange);
                }
                default -> exchange.sendResponseHeaders(404, -1);
            }
        }
    }

    private static boolean allowsMethod(HttpExchange exchange, String method) throws IOException {
        if (exchange.getRequestMethod().equals(method)) return true;
        exchange.getResponseHeaders().set("Allow", method);
        exchange.sendResponseHeaders(405, -1);
        return false;
    }

    private void getDay(HttpExchange exchange) throws IOException {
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

        StudyJournalService.StudyDay day;
        try {
            day = journal.getDay(userId, date);
        } catch (SQLException e) {
            exchange.sendResponseHeaders(500, -1);
            return;
        }

        sendJson(exchange, toJson(day));
    }

    private void getTotals(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getRawQuery();
        var match = TOTALS_QUERY.matcher(query == null ? "" : query);
        if (!match.matches()) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        LocalDate start;
        LocalDate end;
        try {
            start = LocalDate.parse(match.group(1));
            end = LocalDate.parse(match.group(2));
        } catch (DateTimeParseException e) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        long days = ChronoUnit.DAYS.between(start, end);
        if (days < 1 || days > MAX_TOTALS_DAYS) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        StringJoiner totals = new StringJoiner(",", "[", "]");
        try {
            for (var day : journal.getDailyTotals(userId, start, end)) {
                totals.add("{\"date\":\"" + day.date() + "\",\"totalSeconds\":" + day.totalSeconds() + "}");
            }
        } catch (SQLException e) {
            exchange.sendResponseHeaders(500, -1);
            return;
        }
        sendJson(exchange, totals.toString());
    }

    private static void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
    }

    private void saveNote(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getRawQuery();
        if (query == null || !query.matches("sessionId=[1-9][0-9]*")) {
            exchange.sendResponseHeaders(400, -1);
            return;
        }

        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.split(";", 2)[0].strip().equalsIgnoreCase("application/json")) {
            exchange.sendResponseHeaders(415, -1);
            return;
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_NOTE_BODY_BYTES + 1);
        if (body.length > MAX_NOTE_BODY_BYTES) {
            exchange.sendResponseHeaders(413, -1);
            return;
        }

        boolean saved;
        try {
            long sessionId = Long.parseLong(query.substring("sessionId=".length()));
            String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            saved = journal.saveNote(userId, sessionId, readNote(json));
        } catch (IllegalArgumentException | CharacterCodingException e) {
            exchange.sendResponseHeaders(400, -1);
            return;
        } catch (SQLException e) {
            exchange.sendResponseHeaders(500, -1);
            return;
        }
        exchange.sendResponseHeaders(saved ? 204 : 404, -1);
    }

    private static String readNote(String json) {
        var note = NOTE_JSON.matcher(json);
        if (!note.matches()) throw new IllegalArgumentException("Expected a JSON note string");

        var escapes = JSON_ESCAPE.matcher(note.group(1));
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
            escapes.appendReplacement(decoded, Matcher.quoteReplacement(String.valueOf(character)));
        }
        String value = escapes.appendTail(decoded).toString();
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(value)) {
            throw new IllegalArgumentException("Invalid Unicode in note");
        }
        return value;
    }

    private static String toJson(StudyJournalService.StudyDay day) {
        StringJoiner sessions = new StringJoiner(",", "[", "]");
        for (var session : day.sessions()) {
            sessions.add("{\"id\":" + session.id()
                    + ",\"startedAt\":" + session.startedAt()
                    + ",\"completedAt\":" + session.completedAt()
                    + ",\"secondsOnDate\":" + session.secondsOnDate()
                    + ",\"note\":" + jsonString(session.note()) + "}");
        }
        return "{\"date\":\"" + day.date() + "\",\"sessions\":" + sessions
                + ",\"totalSeconds\":" + day.totalSeconds() + "}";
    }

    private static String jsonString(String value) {
        if (value == null) return "null";

        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == '"' || character == '\\') {
                json.append('\\').append(character);
            } else if (character < 0x20) {
                json.append(String.format("\\u%04x", (int) character));
            } else {
                json.append(character);
            }
        }
        return json.append('"').toString();
    }
}
