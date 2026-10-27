package domain.model;
import java.util.Objects;

public class User {
    private final String username;
    private final String password;
    private final Role role;

    /**
     * Creates a demo account.
     * @param username login name
     * @param password password
     * @param role customer or manager
     */
    public User(String username, String password, Role role) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }
        this.username = username;
        this.password = password;
        this.role = Objects.requireNonNull(role, "Role is required");
    }

    /** @return the login name */
    public String getUsername() {
        return username;
    }

    /** @return the account role */
    public Role getRole() {
        return role;
    }

    /**
     * Checks the  password without exposing it.
     * @param enteredPassword password entered at login
     * @return whether the password matches
     */
    public boolean passwordMatches(String enteredPassword) {
        return password.equals(enteredPassword);
    }
}
