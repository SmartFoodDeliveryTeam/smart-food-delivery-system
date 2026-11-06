package domain.model;

import java.util.Objects;

public record OrderEvent(Type type, Order order, OrderStatus previousStatus) {
    public enum Type { STATUS_CHANGED, DRIVER_ASSIGNED }

    public OrderEvent {
        Objects.requireNonNull(type, "Event type is required");
        Objects.requireNonNull(order, "Event order is required");
    }
}
