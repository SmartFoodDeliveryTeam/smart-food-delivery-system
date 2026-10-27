package application.usecase;

import application.port.UserRepository;
import domain.model.User;

public class AuthService {
    private final UserRepository users;

    public AuthService(UserRepository users) {
        this.users = users;
    }

    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        User user = users.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));
        if (!user.passwordMatches(password)) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        return user;
    }
}
