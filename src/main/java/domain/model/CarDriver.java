package domain.model;

import java.math.BigDecimal;

public record CarDriver() implements DriverType {
    public String name() { return "CAR"; }
    public boolean supports(Order order) {
        return order.getDistanceKm().compareTo(new BigDecimal("100")) <= 0 && order.getItemCount() <= 200;
    }
}
