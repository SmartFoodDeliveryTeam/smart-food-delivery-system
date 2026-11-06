package domain.policy;

import domain.model.Driver;
import java.util.List;
import java.util.Optional;

public interface DriverSelectionStrategy {
    Optional<Driver> select(String restaurantId, List<Driver> drivers);
}
