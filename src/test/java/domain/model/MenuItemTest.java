package domain.model;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MenuItemTest {
    @Test
    void itemRetainsItsExactPriceAndAvailability() {
        MenuItem item = new MenuItem("Salad", new BigDecimal("10.50"), true);
        assertEquals("Salad", item.getName());
        assertEquals(new BigDecimal("10.50"), item.getPrice());
        assertTrue(item.isAvailable());
    }

    @Test
    void missingOrBlankNameIsRejected() {
        for (String name : new String[]{null, "", "   "}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new MenuItem(name, BigDecimal.ONE, true));
        }
    }

    @Test
    void negativeOrMissingPriceIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new MenuItem("Salad", new BigDecimal("-0.01"), true));
        assertThrows(IllegalArgumentException.class, () -> new MenuItem("Salad", null, true));
    }

    @Test
    void zeroPriceIsAllowedAndUnavailableItemKeepsItsState() {
        MenuItem item = new MenuItem("Water", BigDecimal.ZERO, false);
        assertEquals(BigDecimal.ZERO, item.getPrice());
        assertFalse(item.isAvailable());
    }
}
