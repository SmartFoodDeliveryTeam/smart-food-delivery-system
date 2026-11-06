package infrastructure.persistence;

import domain.model.Role;
import domain.model.User;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class UserEmailTest {
    @TempDir Path directory;

    @Test
    void loadsLegacyAndEmailAccountsWithoutChangingCredentials() throws Exception {
        Path file = directory.resolve("users.txt");
        String data = "customer|customer123|CUSTOMER| customer@example.test \nmanager|manager123|MANAGER\nother|pass|CUSTOMER|\n";
        Files.writeString(file, data);
        FileUserRepository users = new FileUserRepository(file);
        User customer = users.findByUsername("customer").orElseThrow();
        assertEquals("customer@example.test", customer.getEmail());
        assertTrue(customer.passwordMatches("customer123"));
        assertEquals(Role.CUSTOMER, customer.getRole());
        assertNull(users.findByUsername("manager").orElseThrow().getEmail());
        assertNull(users.findByUsername("other").orElseThrow().getEmail());
        assertEquals(data, Files.readString(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "bad", "a@", "@example.test", "a b@example.test", "a@example.test\r\nBcc:x@example.test"})
    void invalidEmailAddressesAreRejected(String email) {
        assertThrows(IllegalArgumentException.class, () -> new User("c", "pass", Role.CUSTOMER, email));
    }

    @Test
    void invalidEmailOrExtraColumnsReportDataError() throws Exception {
        Path file = directory.resolve("users.txt");
        FileUserRepository users = new FileUserRepository(file);
        for (String text : new String[]{"c|pass|CUSTOMER|not-an-email", "c|pass|CUSTOMER|a@example.test|extra"}) {
            Files.writeString(file, text);
            assertThrows(IllegalStateException.class, () -> users.findByUsername("c"));
        }
    }
}
