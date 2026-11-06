package domain.model;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DriverTest {
    @Test
    void eligibilityUsesBothAvailabilityAndRestaurant() {
        Driver driver = new Driver("D1", "Ahmad", DriverStatus.AVAILABLE, "R1", BigDecimal.ZERO, 0);
        assertTrue(driver.canServe("R1"));
        assertFalse(driver.canServe("R3"));
        assertFalse(driver.canServe(null));
        Driver busy = driver.withStatus(DriverStatus.BUSY);
        assertFalse(busy.canServe("R1"));
        assertEquals(DriverStatus.AVAILABLE, driver.status());
        assertEquals(driver.id(), busy.id());
        assertEquals(driver.name(), busy.name());
        assertEquals(driver.restaurantId(), busy.restaurantId());
        assertEquals(driver.distanceKm(), busy.distanceKm());
        assertEquals(driver.pickupMinutes(), busy.pickupMinutes());
    }

    @Test
    void requiredFieldsAndPickupEstimatesAreValidated() {
        for (String value : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new Driver(value, "Ahmad", DriverStatus.AVAILABLE, "R1", BigDecimal.ONE, 3));
            assertThrows(IllegalArgumentException.class,
                    () -> new Driver("D1", value, DriverStatus.AVAILABLE, "R1", BigDecimal.ONE, 3));
            assertThrows(IllegalArgumentException.class,
                    () -> new Driver("D1", "Ahmad", DriverStatus.AVAILABLE, value, BigDecimal.ONE, 3));
        }
        assertThrows(IllegalArgumentException.class,
                () -> new Driver("D1", "Ahmad", null, "R1", BigDecimal.ONE, 3));
        assertThrows(IllegalArgumentException.class,
                () -> new Driver("D1", "Ahmad", DriverStatus.AVAILABLE, "R1", null, 3));
        assertThrows(IllegalArgumentException.class,
                () -> new Driver("D1", "Ahmad", DriverStatus.AVAILABLE, "R1", BigDecimal.ONE.negate(), 3));
        assertThrows(IllegalArgumentException.class,
                () -> new Driver("D1", "Ahmad", DriverStatus.AVAILABLE, "R1", BigDecimal.ONE, -1));
    }
}
