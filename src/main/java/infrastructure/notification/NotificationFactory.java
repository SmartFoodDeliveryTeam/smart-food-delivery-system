package infrastructure.notification;

import application.port.NotificationService;
import application.port.UserRepository;
import application.usecase.EmailNotificationService;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.nio.file.Path;
import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvException;

public final class NotificationFactory {
    private NotificationFactory() {
    }

    public static Map<String, String> loadSettings(Path directory, Map<String, String> environment) {
        if ("console".equalsIgnoreCase(environment.getOrDefault("NOTIFICATION_MODE", "").trim())) {
            return new HashMap<>(environment);
        }
        try {
            Map<String, String> settings = new HashMap<>();
            Dotenv dotenv = Dotenv.configure().directory(directory.toString()).ignoreIfMissing().load();
            dotenv.entries().forEach(entry -> settings.put(entry.getKey(), entry.getValue()));
            settings.putAll(environment);
            return settings;
        } catch (DotenvException e) {
            throw new IllegalStateException("Cannot read .env notification settings");
        }
    }

    private static Map<String, String> emailSettings(Map<String, String> values) {
        Map<String, String> settings = new HashMap<>(values);
        settings.putIfAbsent("SMTP_USER", settings.get("EMAIL_USERNAME"));
        settings.putIfAbsent("SMTP_PASSWORD", settings.get("EMAIL_PASSWORD"));
        settings.putIfAbsent("SMTP_HOST", "smtp.gmail.com");
        return settings;
    }

    public static NotificationService create(UserRepository users, Map<String, String> settings) {
        return switch (settings.getOrDefault("NOTIFICATION_MODE", "console").trim().toLowerCase(Locale.ROOT)) {
            case "console" -> new ConsoleNotificationService();
            case "email" -> new EmailNotificationService(users, new EmailService(emailSettings(settings)));
            default -> throw new IllegalStateException("NOTIFICATION_MODE must be console or email");
        };
    }
}
