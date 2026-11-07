package domain.policy;

import java.math.BigDecimal;
import java.math.RoundingMode;

public interface DeliveryPricingStrategy {
    BigDecimal calculate(BigDecimal distanceKm);

    static DeliveryPricingStrategy perKm(BigDecimal rate) {
        if (rate == null || rate.signum() < 0) {
            throw new IllegalArgumentException("Delivery rate must be non-negative");
        }
        return distance -> {
            if (distance == null || distance.signum() < 0) {
                throw new IllegalArgumentException("Delivery distance must be non-negative");
            }
            return distance.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        };
    }
}
