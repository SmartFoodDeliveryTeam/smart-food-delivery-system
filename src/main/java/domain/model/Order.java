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
    private final String driverId;

    public Order(String id, String customerUsername, String restaurantId, String deliveryAddress,
                 List<OrderItem> items, OrderStatus status) {
        this(id, customerUsername, restaurantId, deliveryAddress, items, status, null);
    }

    public Order(String id, String customerUsername, String restaurantId, String deliveryAddress,
                 List<OrderItem> items, OrderStatus status, String driverId) {
        if (id == null || id.isBlank() || customerUsername == null || customerUsername.isBlank()
                || restaurantId == null || restaurantId.isBlank()
                || deliveryAddress == null || deliveryAddress.isBlank()) {
            throw new IllegalArgumentException("Order ID, customer, restaurant and address are required");
        }
        if (items == null || items.isEmpty() || items.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        if (driverId != null && driverId.isBlank()) {
            throw new IllegalArgumentException("Assigned driver ID cannot be blank");
        }
        if ((status == OrderStatus.OUT_FOR_DELIVERY || status == OrderStatus.DELIVERED) && driverId == null) {
            throw new IllegalArgumentException("A delivery order must have an assigned driver");
        }
        this.driverId = driverId;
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
    public String getDriverId() { return driverId; }

    public boolean canAssignDriver() {
        return driverId == null && (status == OrderStatus.PENDING || status == OrderStatus.PREPARING);
    }

    public boolean hasActiveDriverAssignment() {
        return driverId != null && status != OrderStatus.CANCELLED && status != OrderStatus.DELIVERED;
    }

    public Order assignDriver(String selectedDriverId) {
        if (!canAssignDriver()) {
            throw new IllegalArgumentException("Order already has a driver or does not accept assignment");
        }
        if (selectedDriverId == null || selectedDriverId.isBlank()) {
            throw new IllegalArgumentException("Driver ID is required");
        }
        return new Order(id, customerUsername, restaurantId, deliveryAddress, items, status, selectedDriverId);
    }

    public Order sendOutForDelivery() {
        if (status != OrderStatus.PREPARING || driverId == null) {
            throw new IllegalArgumentException("Only preparing orders with an assigned driver can leave for delivery");
        }
        return withStatus(OrderStatus.OUT_FOR_DELIVERY);
    }

    public Order markDelivered() {
        if (status != OrderStatus.OUT_FOR_DELIVERY) {
            throw new IllegalArgumentException("Only orders out for delivery can be marked delivered");
        }
        return withStatus(OrderStatus.DELIVERED);
    }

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
        return new Order(id, customerUsername, restaurantId, deliveryAddress, items, next, driverId);
    }
}
