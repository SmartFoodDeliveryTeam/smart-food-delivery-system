package domain.policy;

import domain.model.Driver;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class FastestDriverStrategy implements DriverSelectionStrategy {
    @Override
    public Optional<Driver> select(String restaurantId, List<Driver> drivers) {
        return drivers.stream().filter(driver -> driver.canServe(restaurantId))
                .min(Comparator.comparingInt(Driver::pickupMinutes).thenComparing(Driver::id));
    }
}
