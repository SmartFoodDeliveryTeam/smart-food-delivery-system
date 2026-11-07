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
    private final Bill bill;
    private final PaymentStatus paymentStatus;
    private final BigDecimal distanceKm;
    private final OrderType type;

    public Order(String id, String customerUsername, String restaurantId, String deliveryAddress,
                 List<OrderItem> items, OrderStatus status) {
        this(id, customerUsername, restaurantId, deliveryAddress, items, status, null);
    }

    public Order(String id, String customerUsername, String restaurantId, String deliveryAddress,
                 List<OrderItem> items, OrderStatus status, String driverId) {
        this(id, customerUsername, restaurantId, deliveryAddress, items, status, driverId, null,
                PaymentStatus.UNPAID, BigDecimal.ZERO);
    }

    public Order(String id, String customerUsername, String restaurantId, String deliveryAddress,
                 List<OrderItem> items, OrderStatus status, String driverId, Bill bill,
                 PaymentStatus paymentStatus, BigDecimal distanceKm) {
        this(id, customerUsername, restaurantId, deliveryAddress, items, status, driverId, bill,
                paymentStatus, distanceKm, new StandardOrder());
    }

    public Order(String id, String customerUsername, String restaurantId, String deliveryAddress,
                 List<OrderItem> items, OrderStatus status, String driverId, Bill bill,
                 PaymentStatus paymentStatus, BigDecimal distanceKm, OrderType type) {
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
        if (distanceKm == null || distanceKm.signum() < 0 || paymentStatus == null) {
            throw new IllegalArgumentException("Distance and payment status are required");
        }
        BigDecimal subtotal = items.stream().map(OrderItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (bill != null && bill.subtotal().compareTo(subtotal) != 0) {
            throw new IllegalArgumentException("Bill subtotal does not match order items");
        }
        if (paymentStatus == PaymentStatus.PAID && bill == null) {
            throw new IllegalArgumentException("A paid order requires a bill");
        }
        this.type = Objects.requireNonNull(type, "Order type is required");
        this.bill = bill;
        this.paymentStatus = paymentStatus;
        this.distanceKm = distanceKm;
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

    public OrderType getType() { return type; }
    public long getItemCount() { return items.stream().mapToLong(OrderItem::quantity).sum(); }

    public Bill getBill() { return bill; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public BigDecimal getDistanceKm() { return distanceKm; }

    public Order withBill(Bill nextBill, BigDecimal distance) {
        if (status != OrderStatus.PENDING || paymentStatus == PaymentStatus.PAID || bill != null) {
            throw new IllegalArgumentException("Only unbilled pending orders can be priced");
        }
        return copy(status, driverId, Objects.requireNonNull(nextBill), paymentStatus, distance);
    }

    public Order markPaid() {
        if (bill == null || paymentStatus == PaymentStatus.PAID || status == OrderStatus.CANCELLED
                || status == OrderStatus.DELIVERED) {
            throw new IllegalArgumentException("Order cannot accept payment");
        }
        return copy(status, driverId, bill, PaymentStatus.PAID, distanceKm);
    }

    public Order confirm() {
        return transition(OrderStatus.PENDING, OrderStatus.CONFIRMED);
    }

    public Order markReady() {
        return transition(OrderStatus.PREPARING, OrderStatus.READY);
    }

    public boolean canAssignDriver() {
        return driverId == null && (status == OrderStatus.PENDING || status == OrderStatus.CONFIRMED
                || status == OrderStatus.PREPARING || status == OrderStatus.READY);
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
        return copy(status, selectedDriverId, bill, paymentStatus, distanceKm);
    }

    public Order sendOutForDelivery() {
        if (status != OrderStatus.READY || driverId == null) {
            throw new IllegalArgumentException("Only ready orders with an assigned driver can leave for delivery");
        }
        return withStatus(OrderStatus.OUT_FOR_DELIVERY);
    }

    public Order markDelivered() {
        return transition(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED);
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
        return transition(OrderStatus.CONFIRMED, OrderStatus.PREPARING);
    }

    private Order transition(OrderStatus expected, OrderStatus next) {
        if (status != expected) {
            throw new IllegalArgumentException("Cannot change order status from " + status + " to " + next);
        }
        return withStatus(next);
    }

    private Order withStatus(OrderStatus next) {
        return copy(next, driverId, bill, paymentStatus, distanceKm);
    }

    private Order copy(OrderStatus nextStatus, String nextDriver, Bill nextBill,
                       PaymentStatus nextPayment, BigDecimal distance) {
        return new Order(id, customerUsername, restaurantId, deliveryAddress, items,
                nextStatus, nextDriver, nextBill, nextPayment, distance, type);
    }
}
