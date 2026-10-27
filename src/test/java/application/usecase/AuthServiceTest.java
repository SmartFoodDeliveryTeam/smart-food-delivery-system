package application.usecase;

import application.port.UserRepository;
import domain.model.Role;
import domain.model.User;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private UserRepository users;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        auth = new AuthService(users);
    }

    @Test
    void customerCanLogin() {
        User customer = new User("customer", "customer123", Role.CUSTOMER);
        when(users.findByUsername("customer")).thenReturn(Optional.of(customer));
        User result = auth.login("customer", "customer123");
        assertSame(customer, result);
        assertEquals(Role.CUSTOMER, result.getRole());
        verify(users).findByUsername("customer");
    }

    @Test
    void managerCanLogin() {
        User manager = new User("manager", "manager123", Role.MANAGER);
        when(users.findByUsername("manager")).thenReturn(Optional.of(manager));
        assertEquals(Role.MANAGER, auth.login("manager", "manager123").getRole());
        verify(users).findByUsername("manager");
    }

    @Test
    void wrongPasswordIsRejectedForBothRoles() {
        for (Role role : Role.values()) {
            String username = role.name().toLowerCase();
            when(users.findByUsername(username)).thenReturn(Optional.of(new User(username, "correct", role)));
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> auth.login(username, "wrong"));
            assertEquals("Invalid username or password", error.getMessage());
            verify(users).findByUsername(username);
        }
    }

    @Test
    void unknownUserIsRejected() {
        when(users.findByUsername("unknown")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> auth.login("unknown", "password"));
        verify(users).findByUsername("unknown");
    }

    @Test
    void emptyCredentialsAreRejectedBeforeReadingStorage() {
        assertThrows(IllegalArgumentException.class, () -> auth.login("", "password"));
        assertThrows(IllegalArgumentException.class, () -> auth.login("customer", ""));
        assertThrows(IllegalArgumentException.class, () -> auth.login("   ", "password"));
        assertThrows(IllegalArgumentException.class, () -> auth.login("customer", "   "));
        verifyNoInteractions(users);
    }

    @Test
    void nullCredentialsAreRejectedBeforeReadingStorage() {
        assertThrows(IllegalArgumentException.class, () -> auth.login(null, "password"));
        assertThrows(IllegalArgumentException.class, () -> auth.login("customer", null));
        verifyNoInteractions(users);
    }

    @Test
    void storageFailureIsNotReportedAsWrongCredentials() {
        when(users.findByUsername("customer")).thenThrow(new IllegalStateException("Cannot read users file"));
        assertThrows(IllegalStateException.class, () -> auth.login("customer", "password"));
        verify(users).findByUsername("customer");
    }
}
