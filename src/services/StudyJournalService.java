package services;

import queries.FocusSessionRepository;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class StudyJournalService {
    private final String jdbcUrl;
    private final FocusSessionRepository repository = new FocusSessionRepository();

    public StudyJournalService(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public StudyDay getDay(long userId, LocalDate date) throws SQLException {
        ZoneId zone = ZoneId.systemDefault();
        long dayStart = date.atStartOfDay(zone).toEpochSecond();
        long dayEnd = date.plusDays(1).atStartOfDay(zone).toEpochSecond();

        // A time-zone change can skip a local date entirely.
        if (dayStart == dayEnd) return new StudyDay(date, List.of(), 0);

        try (var connection = DriverManager.getConnection(jdbcUrl)) {
            repository.completeExpired(connection, userId, Instant.now().getEpochSecond());
            var completedSessions = repository.findCompletedOverlapping(connection, userId, dayStart, dayEnd);

            List<StudySession> sessions = new ArrayList<>();
            long totalSeconds = 0;
            for (var session : completedSessions) {
                long overlapStart = Math.max(session.startedAt(), dayStart);
                long overlapEnd = Math.min(session.completedAt(), dayEnd);
                long secondsOnDate = overlapEnd - overlapStart;

                sessions.add(new StudySession(session.id(), session.startedAt(), session.completedAt(),
                        secondsOnDate, session.note()));
                totalSeconds += secondsOnDate;
            }
            return new StudyDay(date, List.copyOf(sessions), totalSeconds);
        }
    }

    public boolean saveNote(long userId, long sessionId, String note) throws SQLException {
        if (note == null) {
            throw new IllegalArgumentException("Note must be text");
        }
        if (note.codePointCount(0, note.length()) > 499) {
            throw new IllegalArgumentException("Note must be at most 499 characters");
        }

        try (var connection = DriverManager.getConnection(jdbcUrl)) {
            return repository.saveNote(connection, userId, sessionId, note);
        }
    }

    public List<DailyTotal> getDailyTotals(long userId, LocalDate startDate, LocalDate endDateExclusive)
            throws SQLException {
        if (!startDate.isBefore(endDateExclusive)) {
            throw new IllegalArgumentException("Range end must be after range start");
        }

        ZoneId zone = ZoneId.systemDefault();
        long rangeStart = startDate.atStartOfDay(zone).toEpochSecond();
        long rangeEnd = endDateExclusive.atStartOfDay(zone).toEpochSecond();
        var secondsByDate = new LinkedHashMap<LocalDate, Long>();
        for (LocalDate date = startDate; date.isBefore(endDateExclusive); date = date.plusDays(1)) {
            secondsByDate.put(date, 0L);
        }

        if (rangeStart < rangeEnd) {
            try (var connection = DriverManager.getConnection(jdbcUrl)) {
                repository.completeExpired(connection, userId, Instant.now().getEpochSecond());
                var sessions = repository.findCompletedOverlapping(connection, userId, rangeStart, rangeEnd);
                for (var session : sessions) {
                    long segmentStart = Math.max(session.startedAt(), rangeStart);
                    long sessionEnd = Math.min(session.completedAt(), rangeEnd);
                    LocalDate firstDate = Instant.ofEpochSecond(segmentStart).atZone(zone).toLocalDate();
                    for (LocalDate date = firstDate; segmentStart < sessionEnd; date = date.plusDays(1)) {
                        long nextMidnight = date.plusDays(1).atStartOfDay(zone).toEpochSecond();
                        if (nextMidnight <= segmentStart) continue;
                        long segmentEnd = Math.min(sessionEnd, nextMidnight);
                        secondsByDate.merge(date, segmentEnd - segmentStart, Long::sum);
                        segmentStart = segmentEnd;
                    }
                }
            }
        }

        return secondsByDate.entrySet().stream()
                .map(entry -> new DailyTotal(entry.getKey(), entry.getValue()))
                .toList();
    }

    public record StudyDay(LocalDate date, List<StudySession> sessions, long totalSeconds) {}

    public record StudySession(long id, long startedAt, long completedAt, long secondsOnDate, String note) {}

    public record DailyTotal(LocalDate date, long totalSeconds) {}
}
