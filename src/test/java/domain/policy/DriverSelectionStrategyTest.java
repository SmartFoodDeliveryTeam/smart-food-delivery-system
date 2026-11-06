package domain.policy;

import domain.model.Driver;
import domain.model.DriverStatus;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class DriverSelectionStrategyTest {
    private Driver driver(String id, DriverStatus status, String restaurant, String distance, int minutes) {
        return new Driver(id, id, status, restaurant, new BigDecimal(distance), minutes);
    }

    private DriverSelectionStrategy strategy(String name) {
        return name.equals("nearest") ? new NearestDriverStrategy() : new FastestDriverStrategy();
    }

    @Test
    void nearestAndFastestChooseUsingDifferentMetrics() {
        List<Driver> drivers = List.of(
                driver("D1", DriverStatus.AVAILABLE, "R1", "1.2", 8),
                driver("D2", DriverStatus.AVAILABLE, "R1", "3.0", 4),
                driver("D3", DriverStatus.BUSY, "R1", "0.1", 1),
                driver("D4", DriverStatus.AVAILABLE, "R3", "0.0", 0));
        assertEquals("D1", new NearestDriverStrategy().select("R1", drivers).orElseThrow().id());
        assertEquals("D2", new FastestDriverStrategy().select("R1", drivers).orElseThrow().id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"nearest", "fastest"})
    void emptyBusyAndOtherRestaurantCandidatesAreNotEligible(String name) {
        DriverSelectionStrategy strategy = strategy(name);
        assertTrue(strategy.select("R1", List.of()).isEmpty());
        assertTrue(strategy.select("R1", List.of(
                driver("D1", DriverStatus.BUSY, "R1", "0", 0),
                driver("D2", DriverStatus.AVAILABLE, "R3", "0", 0))).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"nearest", "fastest"})
    void tiesUseDriverIdAndDoNotDependOnFileOrder(String name) {
        Driver a = driver("D1", DriverStatus.AVAILABLE, "R1", "1.20", 5);
        Driver b = driver("D2", DriverStatus.AVAILABLE, "R1", "1.2", 5);
        assertEquals(a, strategy(name).select("R1", List.of(b, a)).orElseThrow());
        assertEquals(a, strategy(name).select("R1", List.of(a, b)).orElseThrow());
    }
}
