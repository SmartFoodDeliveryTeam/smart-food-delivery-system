package domain.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RestaurantTest {
    @Test
    void restaurantKeepsItsIdentityStatusAndMenu() {
        MenuItem item = new MenuItem("Salad", new BigDecimal("10.50"), true);
        Restaurant restaurant = new Restaurant("R1", "Kitchen", true, List.of(item));
        assertEquals("R1", restaurant.getId());
        assertEquals("Kitchen", restaurant.getName());
        assertTrue(restaurant.isOpen());
        assertEquals(List.of(item), restaurant.getMenu());
    }

    @Test
    void missingOrBlankIdIsRejected() {
        for (String id : new String[]{null, "", "   "}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new Restaurant(id, "Kitchen", true, List.of()));
        }
    }

    @Test
    void missingOrBlankNameIsRejected() {
        for (String name : new String[]{null, "", "   "}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new Restaurant("R1", name, true, List.of()));
        }
    }

    @Test
    void changingTheOriginalListDoesNotChangeTheMenu() {
        List<MenuItem> menu = new ArrayList<>();
        Restaurant restaurant = new Restaurant("R1", "Kitchen", false, menu);
        menu.add(new MenuItem("Salad", BigDecimal.TEN, true));
        assertFalse(restaurant.isOpen());
        assertTrue(restaurant.getMenu().isEmpty());
    }

    @Test
    void callersCannotModifyTheMenuDirectly() {
        Restaurant restaurant = new Restaurant("R1", "Kitchen", true, List.of());
        assertThrows(UnsupportedOperationException.class,
                () -> restaurant.getMenu().add(new MenuItem("Salad", BigDecimal.TEN, true)));
    }
}
