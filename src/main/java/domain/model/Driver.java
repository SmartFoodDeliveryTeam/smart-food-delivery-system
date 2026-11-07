package domain.model;

import java.math.BigDecimal;

public record Driver(String id, String name, DriverStatus status, String restaurantId,
                     BigDecimal distanceKm, int pickupMinutes, DriverType type) {
    public Driver(String id, String name, DriverStatus status, String restaurantId, BigDecimal distanceKm, int pickupMinutes) {
        this(id, name, status, restaurantId, distanceKm, pickupMinutes, new CarDriver());
    }

    public Driver {
        if (id == null || id.isBlank() || name == null || name.isBlank()
                || restaurantId == null || restaurantId.isBlank()) {
            throw new IllegalArgumentException("Driver ID, name and restaurant are required");
        }
        if (type == null || status == null || distanceKm == null || distanceKm.signum() < 0 || pickupMinutes < 0) {
            throw new IllegalArgumentException("Driver status and non-negative pickup estimates are required");
        }
    }

    public boolean canServe(String requestedRestaurantId) {
        return status == DriverStatus.AVAILABLE && restaurantId.equals(requestedRestaurantId);
    }

    public Driver withStatus(DriverStatus next) {
        return new Driver(id, name, next, restaurantId, distanceKm, pickupMinutes, type);
    }
}
