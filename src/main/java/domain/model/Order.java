package domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class Order {
    private final String id;
    private final String customerUsername;
    private final String restaurantId;
    private final String deliveryAddress;
    private final List<OrderItem> items;
    private final OrderStatus status;

    public Order(String id, String customerUsername, String restaurantId, String deliveryAddress,
                 List<OrderItem> items, OrderStatus status) {
        if (id == null || id.isBlank() || customerUsername == null || customerUsername.isBlank()
                || restaurantId == null || restaurantId.isBlank()
                || deliveryAddress == null || deliveryAddress.isBlank()) {
            throw new IllegalArgumentException("Order ID, customer, restaurant and address are required");
        }
        if (items == null || items.isEmpty() || items.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        this.id = id;
        this.customerUsername = customerUsername;
        this.restaurantId = restaurantId;
        this.deliveryAddress = deliveryAddress;
        this.items = List.copyOf(items);
        this.status = Objects.requireNonNull(status, "Order status is required");
    }

    public String getId() { return id; }
    public String getCustomerUsername() { return customerUsername; }
    public String getRestaurantId() { return restaurantId; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public List<OrderItem> getItems() { return items; }
    public OrderStatus getStatus() { return status; }

    public BigDecimal getTotal() {
        return items.stream().map(OrderItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Order cancel() {
        if (status == OrderStatus.CANCELLED) {
            throw new IllegalArgumentException("Order is already cancelled");
        }
        if (status != OrderStatus.PENDING) {
            throw new IllegalArgumentException("Order cannot be cancelled after preparation has started");
        }
        return withStatus(OrderStatus.CANCELLED);
    }

    public Order startPreparation() {
        if (status != OrderStatus.PENDING) {
            throw new IllegalArgumentException("Only pending orders can start preparation");
        }
        return withStatus(OrderStatus.PREPARING);
    }

    private Order withStatus(OrderStatus next) {
        return new Order(id, customerUsername, restaurantId, deliveryAddress, items, next);
    }
}
