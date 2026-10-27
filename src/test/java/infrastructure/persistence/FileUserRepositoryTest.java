package infrastructure.persistence;

import domain.model.Role;
import domain.model.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FileUserRepositoryTest {
    @TempDir
    Path directory;
    private Path file;
    private FileUserRepository users;

    @BeforeEach
    void setUp() throws IOException {
        file = directory.resolve("users.txt");
        Files.writeString(file, "customer|customer123|CUSTOMER\nmanager|manager123|MANAGER\n");
        users = new FileUserRepository(file);
    }

    @Test
    void loadsBothRolesAndPasswords() {
        User customer = users.findByUsername("customer").orElseThrow();
        User manager = users.findByUsername("manager").orElseThrow();
        assertEquals(Role.CUSTOMER, customer.getRole());
        assertEquals(Role.MANAGER, manager.getRole());
        assertTrue(customer.passwordMatches("customer123"));
        assertTrue(manager.passwordMatches("manager123"));
    }

    @Test
    void unknownUsernameIsAbsent() {
        assertTrue(users.findByUsername("missing").isEmpty());
    }

    @Test
    void emptyFileReturnsNoUsers() throws IOException {
        Files.writeString(file, "");
        assertTrue(users.findByUsername("customer").isEmpty());
    }

    @Test
    void blankLinesAreIgnored() throws IOException {
        Files.writeString(file, "\n   \ncustomer|customer123|CUSTOMER\n");
        assertTrue(users.findByUsername("customer").isPresent());
    }

    @Test
    void fileChangesAreReadAndSurviveNewRepositoryInstances() throws IOException {
        Files.writeString(file, "aleen|newpass|CUSTOMER\n");
        assertTrue(users.findByUsername("customer").isEmpty());
        assertTrue(users.findByUsername("aleen").orElseThrow().passwordMatches("newpass"));
        assertEquals("aleen", new FileUserRepository(file).findByUsername("aleen").orElseThrow().getUsername());
        assertEquals("aleen|newpass|CUSTOMER\n", Files.readString(file));
    }

    @Test
    void duplicateUsernamesAreRejected() throws IOException {
        Files.writeString(file, "customer|one|CUSTOMER\ncustomer|two|MANAGER\n");
        assertThrows(IllegalStateException.class, () -> users.findByUsername("customer"));
    }

    @Test
    void wrongColumnCountsAreRejected() throws IOException {
        for (String row : new String[]{"customer|password", "customer|password|CUSTOMER|extra"}) {
            Files.writeString(file, row);
            assertThrows(IllegalStateException.class, () -> users.findByUsername("customer"));
        }
    }

    @Test
    void unknownRolesAreRejected() throws IOException {
        Files.writeString(file, "customer|password|OWNER");
        assertThrows(IllegalStateException.class, () -> users.findByUsername("customer"));
    }

    @Test
    void blankCredentialsAreRejected() throws IOException {
        for (String row : new String[]{"|password|CUSTOMER", "customer||CUSTOMER"}) {
            Files.writeString(file, row);
            assertThrows(IllegalStateException.class, () -> users.findByUsername("customer"));
        }
    }

    @Test
    void missingFileIsReportedClearly() throws IOException {
        Files.delete(file);
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> users.findByUsername("customer"));
        assertTrue(error.getMessage().startsWith("Cannot read users file:"));
    }
}
