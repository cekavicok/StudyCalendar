package services;

import queries.UserRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.OptionalLong;

public final class AccountService {
    private final PasswordHasher hasher = new PasswordHasher();
    private final UserRepository users = new UserRepository();

    public OptionalLong createAccount(Connection connection, String username, String firstName,
                                      String surname, String password) throws SQLException {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Password must not be empty");
        }
        String passwordHash = hasher.hash(password);
        return users.createAccount(connection, username, firstName, surname, passwordHash);
    }
}
