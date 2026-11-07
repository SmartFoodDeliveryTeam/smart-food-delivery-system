package domain.model;

import java.math.BigDecimal;

public record BicycleDriver() implements DriverType {
    public String name() { return "BICYCLE"; }
    public boolean supports(Order order) {
        return order.getDistanceKm().compareTo(new BigDecimal("5")) <= 0 && order.getItemCount() <= 10;
    }
}
