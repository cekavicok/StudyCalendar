package queries;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import java.util.OptionalLong;

public final class UserRepository {
    public OptionalLong createAccount(Connection connection, String username, String firstName, String surname,
                                      String storedCredential) throws SQLException {
        String sql = """
                INSERT INTO Users (Username, Name, Surname, PasswordHash)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (Username) DO NOTHING
                RETURNING Id
                """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, firstName);
            statement.setString(3, surname);
            statement.setString(4, storedCredential);
            try (var results = statement.executeQuery()) {
                return results.next() ? OptionalLong.of(results.getLong("Id")) : OptionalLong.empty();
            }
        }
    }

    public Optional<AccountCredentials> findByUsername(Connection connection, String username) throws SQLException {
        String sql = "SELECT Id, PasswordHash FROM Users WHERE Username = ?";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (var results = statement.executeQuery()) {
                if (!results.next()) return Optional.empty();
                return Optional.of(new AccountCredentials(results.getLong("Id"), results.getString("PasswordHash")));
            }
        }
    }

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

    public record AccountCredentials(long userId, String storedCredential) {}
}
