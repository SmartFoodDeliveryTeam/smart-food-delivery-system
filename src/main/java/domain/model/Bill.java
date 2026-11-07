package domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Bill(BigDecimal subtotal, BigDecimal deliveryFee, BigDecimal discount, String pricing) {
    public Bill {
        if (subtotal == null || deliveryFee == null || discount == null || pricing == null || pricing.isBlank()
                || subtotal.signum() < 0 || deliveryFee.signum() < 0 || discount.signum() < 0
                || discount.compareTo(subtotal.add(deliveryFee)) > 0) {
            throw new IllegalArgumentException("Invalid bill amounts");
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        deliveryFee = deliveryFee.setScale(2, RoundingMode.HALF_UP);
        discount = discount.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal total() {
        return subtotal.add(deliveryFee).subtract(discount);
    }
}
