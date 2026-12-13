package queries;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

public final class FocusSessionRepository {
    public OptionalLong insert(Connection connection, long userId, long startedAt, long plannedEndAt)
            throws SQLException {
        String sql = """
                INSERT INTO Session (IdUser, StartedAt, PlannedEndAt)
                VALUES (?, ?, ?)
                ON CONFLICT (IdUser) WHERE CompletedAt IS NULL DO NOTHING
                RETURNING Id
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, startedAt);
            statement.setLong(3, plannedEndAt);

            try (var results = statement.executeQuery()) {
                return results.next() ? OptionalLong.of(results.getLong("Id")) : OptionalLong.empty();
            }
        }
    }

    public Optional<ActiveSession> findActive(Connection connection, long userId, long now) throws SQLException {
        String sql = """
                SELECT Id, StartedAt, PlannedEndAt
                FROM Session
                WHERE IdUser = ? AND CompletedAt IS NULL AND PlannedEndAt > ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, now);
            try (var results = statement.executeQuery()) {
                if (!results.next()) return Optional.empty();
                return Optional.of(new ActiveSession(results.getLong("Id"),
                        results.getLong("StartedAt"), results.getLong("PlannedEndAt")));
            }
        }
    }

    public OptionalLong stop(Connection connection, long userId, long sessionId, long now) throws SQLException {
        String sql = """
                UPDATE Session
                SET CompletedAt = MIN(?, PlannedEndAt)
                WHERE IdUser = ? AND Id = ? AND CompletedAt IS NULL
                RETURNING CompletedAt
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, now);
            statement.setLong(2, userId);
            statement.setLong(3, sessionId);
            try (var results = statement.executeQuery()) {
                return results.next() ? OptionalLong.of(results.getLong("CompletedAt")) : OptionalLong.empty();
            }
        }
    }

    public void completeExpired(Connection connection, long userId, long now) throws SQLException {
        String sql = """
                UPDATE Session
                SET CompletedAt = PlannedEndAt
                WHERE IdUser = ? AND CompletedAt IS NULL AND PlannedEndAt <= ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, now);
            statement.executeUpdate();
        }
    }

    public List<CompletedSession> findCompletedOverlapping(Connection connection, long userId,
                                                            long rangeStart, long rangeEnd) throws SQLException {
        if (rangeStart >= rangeEnd) {
            throw new IllegalArgumentException("Range end must be after range start");
        }

        String sql = """
                SELECT Id, StartedAt, CompletedAt, Note
                FROM Session
                WHERE IdUser = ? AND StartedAt < ? AND CompletedAt > ? AND CompletedAt > StartedAt
                ORDER BY StartedAt, Id
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, rangeEnd);
            statement.setLong(3, rangeStart);
            try (var results = statement.executeQuery()) {
                List<CompletedSession> sessions = new ArrayList<>();
                while (results.next()) {
                    sessions.add(new CompletedSession(results.getLong("Id"),
                            results.getLong("StartedAt"), results.getLong("CompletedAt"), results.getString("Note")));
                }
                return sessions;
            }
        }
    }

    public boolean saveNote(Connection connection, long userId, long sessionId, String note) throws SQLException {
        String sql = """
                UPDATE Session
                SET Note = ?
                WHERE IdUser = ? AND Id = ? AND CompletedAt IS NOT NULL
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, note);
            statement.setLong(2, userId);
            statement.setLong(3, sessionId);
            return statement.executeUpdate() == 1;
        }
    }

    public record ActiveSession(long id, long startedAt, long plannedEndAt) {}

    public record CompletedSession(long id, long startedAt, long completedAt, String note) {}
}
