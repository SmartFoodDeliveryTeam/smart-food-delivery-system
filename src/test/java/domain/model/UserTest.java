package domain.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UserTest {
    @Test
    void accountKeepsItsUsernameAndRoleAndChecksPassword() {
        User user = new User("aleen", "demo123", Role.CUSTOMER);
        assertEquals("aleen", user.getUsername());
        assertEquals(Role.CUSTOMER, user.getRole());
        assertTrue(user.passwordMatches("demo123"));
        assertFalse(user.passwordMatches("wrong"));
        assertFalse(user.passwordMatches(null));
    }

    @Test
    void missingOrBlankUsernameIsRejected() {
        for (String username : new String[]{null, "", "   "}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new User(username, "demo123", Role.CUSTOMER));
        }
    }

    @Test
    void missingOrBlankPasswordIsRejected() {
        for (String password : new String[]{null, "", "   "}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new User("aleen", password, Role.CUSTOMER));
        }
    }

    @Test
    void missingRoleIsRejected() {
        assertThrows(NullPointerException.class, () -> new User("aleen", "demo123", null));
    }
}
