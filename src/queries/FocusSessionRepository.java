package queries;

import java.sql.Connection;
import java.sql.SQLException;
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

    public record ActiveSession(long id, long startedAt, long plannedEndAt) {}
}
