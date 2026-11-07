package domain.model;

import java.math.BigDecimal;

public record MotorcycleDriver() implements DriverType {
    public String name() { return "MOTORCYCLE"; }
    public boolean supports(Order order) {
        return order.getDistanceKm().compareTo(new BigDecimal("20")) <= 0 && order.getItemCount() <= 30;
    }
}
