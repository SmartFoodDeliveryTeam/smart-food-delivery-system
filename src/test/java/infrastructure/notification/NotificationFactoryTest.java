package infrastructure.notification;

import application.port.UserRepository;
import application.usecase.EmailNotificationService;
import java.util.HashMap;
import java.util.Map;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationFactoryTest {
    @TempDir Path directory;

    @Test
    void loadsDotenvAndLetsProvidedEnvironmentOverrideItsValues() throws Exception {
        Files.writeString(directory.resolve(".env"), "EMAIL_TEST_FILE_ONLY=from-file\nEMAIL_TEST_OVERRIDE=file\nNOTIFICATION_MODE=console\n");
        Map<String, String> settings = NotificationFactory.loadSettings(directory,
                Map.of("EMAIL_TEST_OVERRIDE", "environment", "NOTIFICATION_MODE", "email"));
        assertEquals("from-file", settings.get("EMAIL_TEST_FILE_ONLY"));
        assertEquals("environment", settings.get("EMAIL_TEST_OVERRIDE"));
        assertEquals("email", settings.get("NOTIFICATION_MODE"));
    }

    @Test
    void absentDotenvIsOptionalAndMalformedFileDoesNotExposeItsContents() throws Exception {
        assertEquals("console", NotificationFactory.loadSettings(directory, Map.of("NOTIFICATION_MODE", "console"))
                .get("NOTIFICATION_MODE"));
        Files.writeString(directory.resolve(".env"), "EMAIL_PASSWORD=local-secret\nnot a valid declaration\n");
        assertEquals("console", NotificationFactory.loadSettings(directory, Map.of("NOTIFICATION_MODE", "console"))
                .get("NOTIFICATION_MODE"));
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> NotificationFactory.loadSettings(directory, Map.of()));
        assertEquals("Cannot read .env notification settings", error.getMessage());
        assertFalse(error.getMessage().contains("local-secret"));
    }

    @Test
    void acceptsTheUploadedFilesEmailCredentialNames() {
        Map<String, String> settings = Map.of("NOTIFICATION_MODE", "email", "EMAIL_USERNAME", "sender@example.test",
                "EMAIL_PASSWORD", "test-password");
        assertInstanceOf(EmailNotificationService.class, NotificationFactory.create(mock(UserRepository.class), settings));
    }
    @Test
    void defaultModeKeepsExistingConsoleWorkflows() {
        UserRepository users = mock(UserRepository.class);
        assertInstanceOf(ConsoleNotificationService.class, NotificationFactory.create(users, Map.of()));
        assertInstanceOf(ConsoleNotificationService.class, NotificationFactory.create(users, Map.of("NOTIFICATION_MODE", " CONSOLE ")));
        verifyNoInteractions(users);
    }

    @Test
    void emailModeUsesSmtpAdapterAndUnknownModesAreRejected() {
        Map<String, String> settings = new HashMap<>(Map.of("NOTIFICATION_MODE", " EMAIL ", "SMTP_HOST", "smtp.example.test",
                "SMTP_USER", "sender@example.test", "SMTP_PASSWORD", "test-password"));
        assertInstanceOf(EmailNotificationService.class, NotificationFactory.create(mock(UserRepository.class), settings));
        assertThrows(IllegalStateException.class,
                () -> NotificationFactory.create(mock(UserRepository.class), Map.of("NOTIFICATION_MODE", "unknown")));
        assertThrows(IllegalStateException.class,
                () -> NotificationFactory.create(mock(UserRepository.class), Map.of("NOTIFICATION_MODE", "email")));
    }
}
