package queries;

import java.sql.Connection;
import java.sql.SQLException;

public final class UserRepository {
    public String findPasswordHash(Connection connection, long userId, String username) throws SQLException {
        String sql = "SELECT PasswordHash FROM Users WHERE Id = ? AND Username = ?";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, username);
            try (var results = statement.executeQuery()) {
                return results.next() ? results.getString("PasswordHash") : null;
            }
        }
    }
}
