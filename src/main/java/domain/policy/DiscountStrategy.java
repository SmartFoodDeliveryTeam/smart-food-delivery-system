package domain.policy;

import java.math.BigDecimal;
import java.math.RoundingMode;

public interface DiscountStrategy {
    BigDecimal calculate(BigDecimal subtotal);

    static DiscountStrategy percentage(BigDecimal percentage) {
        if (percentage == null || percentage.signum() < 0 || percentage.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Discount percentage must be between 0 and 100");
        }
        return subtotal -> {
            if (subtotal == null || subtotal.signum() < 0) {
                throw new IllegalArgumentException("Subtotal must be non-negative");
            }
            return subtotal.multiply(percentage).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        };
    }
}
