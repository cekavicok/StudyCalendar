package queries;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public final class StudyDayRepository {
    public void saveDescription(Connection connection, long userId, LocalDate date, String description)
            throws SQLException {
        String sql = """
                INSERT INTO StudyDays (IdUser, LocalDate, Description)
                VALUES (?, ?, ?)
                ON CONFLICT (IdUser, LocalDate) DO UPDATE SET Description = excluded.Description
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, date.toString());
            statement.setString(3, description);
            statement.executeUpdate();
        }
    }

    public String findDescription(Connection connection, long userId, LocalDate date) throws SQLException {
        String sql = """
                SELECT Description
                FROM StudyDays
                WHERE IdUser = ? AND LocalDate = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, date.toString());

            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? results.getString("Description") : null;
            }
        }
    }
}
