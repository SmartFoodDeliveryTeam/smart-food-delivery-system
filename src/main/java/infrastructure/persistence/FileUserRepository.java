package infrastructure.persistence;

import application.port.UserRepository;
import domain.model.Role;
import domain.model.User;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class FileUserRepository implements UserRepository {
    private final Path file;

    public FileUserRepository(Path file) {
        this.file = file;
    }

    @Override
    public Optional<User> findByUsername(String username) {
        Map<String, User> users = new HashMap<>();
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = line.split("\\|", -1);
                if (fields.length != 3 && fields.length != 4) {
                    throw new IllegalArgumentException("Expected username|password|role with optional |email");
                }
                String email = fields.length == 4 && !fields[3].isBlank() ? fields[3].trim() : null;
                User user = new User(fields[0], fields[1], Role.valueOf(fields[2]), email);
                if (users.putIfAbsent(user.getUsername(), user) != null) {
                    throw new IllegalArgumentException("Duplicate username: " + user.getUsername());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read users file: " + file, e);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Invalid users file: " + file, e);
        }
        return Optional.ofNullable(users.get(username));
    }
}
