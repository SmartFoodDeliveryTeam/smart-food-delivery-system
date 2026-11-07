package domain.model;

import java.math.BigDecimal;

public record ElectricVehicleDriver(BigDecimal remainingRangeKm) implements DriverType {
    public ElectricVehicleDriver {
        if (remainingRangeKm == null || remainingRangeKm.signum() < 0) {
            throw new IllegalArgumentException("Remaining range must be non-negative");
        }
    }

    public String name() { return "ELECTRIC"; }
    public boolean supports(Order order) {
        return order.getDistanceKm().compareTo(remainingRangeKm) <= 0 && order.getItemCount() <= 200;
    }
}
