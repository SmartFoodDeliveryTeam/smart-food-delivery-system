package domain.policy;

import domain.model.Bill;
import java.math.BigDecimal;
import java.util.Objects;

public interface PricingStrategy {
    PricingStrategy NORMAL = (subtotal, fee) -> new Bill(subtotal, fee, BigDecimal.ZERO, "NORMAL");
    PricingStrategy PEAK_HOUR = (subtotal, fee) ->
            new Bill(subtotal, fee.multiply(new BigDecimal("1.50")), BigDecimal.ZERO, "PEAK");
    PricingStrategy EXPRESS = (subtotal, fee) ->
            new Bill(subtotal, fee.add(new BigDecimal("5.00")), BigDecimal.ZERO, "EXPRESS");

    Bill calculate(BigDecimal subtotal, BigDecimal deliveryFee);

    static PricingStrategy promotional(DiscountStrategy discount) {
        Objects.requireNonNull(discount);
        return (subtotal, fee) -> new Bill(subtotal, fee, discount.calculate(subtotal), "PROMOTIONAL");
    }
}
