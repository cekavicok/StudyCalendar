package services;

import queries.FocusSessionRepository;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;

public final class FocusSessionService {
    private static final int DEFAULT_DURATION_MINUTES = 40;
    private final String jdbcUrl;
    private final FocusSessionRepository repository = new FocusSessionRepository();

    public FocusSessionService(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public Optional<StartedSession> start(long userId, Integer durationMinutes) throws SQLException {
        int minutes = durationMinutes == null ? DEFAULT_DURATION_MINUTES : durationMinutes;
        if (minutes <= 0) {
            throw new IllegalArgumentException("Duration must be a positive number of minutes");
        }

        long startedAt = Instant.now().getEpochSecond();
        long plannedEndAt = startedAt + minutes * 60L;

        try (var connection = DriverManager.getConnection(jdbcUrl)) {
            repository.completeExpired(connection, userId, startedAt);
            var id = repository.insert(connection, userId, startedAt, plannedEndAt);
            return id.isPresent()
                    ? Optional.of(new StartedSession(id.getAsLong(), startedAt, plannedEndAt))
                    : Optional.empty();
        }
    }

    public Optional<StartedSession> findActive(long userId) throws SQLException {
        long now = Instant.now().getEpochSecond();
        try (var connection = DriverManager.getConnection(jdbcUrl)) {
            repository.completeExpired(connection, userId, now);
            return repository.findActive(connection, userId, now)
                    .map(session -> new StartedSession(session.id(), session.startedAt(), session.plannedEndAt()));
        }
    }

    public OptionalLong stop(long userId, long sessionId) throws SQLException {
        long now = Instant.now().getEpochSecond();
        try (var connection = DriverManager.getConnection(jdbcUrl)) {
            return repository.stop(connection, userId, sessionId, now);
        }
    }

    public record StartedSession(long id, long startedAt, long plannedEndAt) {}
}
