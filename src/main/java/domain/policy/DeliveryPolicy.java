package domain.policy;

import java.math.BigDecimal;
import java.util.Set;

public final class DeliveryPolicy {
    private final String zone;
    private final Set<String> restaurantIds;
    private final BigDecimal minimumOrderValue;

    public DeliveryPolicy(String zone, Set<String> restaurantIds, BigDecimal minimumOrderValue) {
        if (zone == null || zone.isBlank() || restaurantIds == null || restaurantIds.isEmpty()
                || restaurantIds.stream().anyMatch(id -> id == null || id.isBlank())
                || minimumOrderValue == null || minimumOrderValue.signum() < 0) {
            throw new IllegalArgumentException("Delivery zone, restaurant IDs and non-negative minimum are required");
        }
        this.zone = zone;
        this.restaurantIds = Set.copyOf(restaurantIds);
        this.minimumOrderValue = minimumOrderValue;
    }

    public void validate(String restaurantId, String address, BigDecimal total) {
        if (!restaurantIds.contains(restaurantId)) {
            throw new IllegalArgumentException("Restaurant is outside the delivery zone");
        }
        if (address == null) {
            throw new IllegalArgumentException("Delivery address is required: city;street;building");
        }
        String[] parts = address.split(";", -1);
        if (parts.length != 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()
                || address.contains("\n") || address.contains("\r")) {
            throw new IllegalArgumentException("Invalid delivery address: use city;street;building");
        }
        if (!zone.equalsIgnoreCase(parts[0].trim())) {
            throw new IllegalArgumentException("Address is outside the delivery zone: " + zone);
        }
        if (total == null || total.compareTo(minimumOrderValue) < 0) {
            throw new IllegalArgumentException("Minimum order value is " + minimumOrderValue.toPlainString() + " NIS");
        }
    }
}
