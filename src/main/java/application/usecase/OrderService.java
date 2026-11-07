package application.usecase;

import application.port.OrderRepository;
import application.port.RestaurantRepository;
import domain.model.MenuItem;
import domain.model.Order;
import domain.model.OrderEvent;
import domain.model.OrderItem;
import domain.model.OrderStatus;
import domain.model.OrderType;
import domain.model.Restaurant;
import domain.model.Role;
import domain.model.StandardOrder;
import domain.model.User;
import domain.policy.DeliveryPolicy;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class OrderService {
    private final RestaurantRepository restaurants;
    private final OrderRepository orders;
    private final DeliveryPolicy policy;
    private final OrderEventPublisher events;
    private final Clock clock;

    public OrderService(RestaurantRepository restaurants, OrderRepository orders, DeliveryPolicy policy) {
        this(restaurants, orders, policy, new OrderEventPublisher(List.of()));
    }

    public OrderService(RestaurantRepository restaurants, OrderRepository orders, DeliveryPolicy policy,
                        OrderEventPublisher events) {
        this(restaurants, orders, policy, events, Clock.systemUTC());
    }

    public OrderService(RestaurantRepository restaurants, OrderRepository orders, DeliveryPolicy policy,
                        OrderEventPublisher events, Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock);
        this.restaurants = restaurants;
        this.orders = orders;
        this.policy = policy;
        this.events = events;
    }

    public Order placeOrder(User customer, String restaurantId, Map<String, Integer> quantities, String address) {
        return placeOrder(customer, restaurantId, quantities, address, new StandardOrder(), BigDecimal.ZERO);
    }

    public Order placeOrder(User customer, String restaurantId, Map<String, Integer> quantities, String address,
                            OrderType type, BigDecimal distance) {
        requireCustomer(customer);
        if (type == null) {
            throw new IllegalArgumentException("Order type is required");
        }
        type.validate(clock.instant());
        requireId(restaurantId, "Restaurant ID");
        if (quantities == null || quantities.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        Restaurant restaurant = restaurants.findById(restaurantId)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));
        if (!restaurant.isOpen()) {
            throw new IllegalArgumentException("Restaurant is closed");
        }
        List<OrderItem> items = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
            requireId(entry.getKey(), "Item ID");
            if (entry.getValue() == null || entry.getValue() <= 0) {
                throw new IllegalArgumentException("Quantity must be a positive whole number");
            }
            List<MenuItem> matching = restaurant.getMenu().stream()
                    .filter(item -> item.getId().equals(entry.getKey())).toList();
            if (matching.size() != 1) {
                throw new IllegalArgumentException("Item not found in selected restaurant: " + entry.getKey());
            }
            MenuItem item = matching.get(0);
            if (!item.isAvailable()) {
                throw new IllegalArgumentException("Item is unavailable: " + item.getName());
            }
            items.add(new OrderItem(item.getId(), item.getName(), item.getPrice(), entry.getValue()));
        }
        Order order = new Order(UUID.randomUUID().toString(), customer.getUsername(), restaurantId,
                address, items, OrderStatus.PENDING, null, null, domain.model.PaymentStatus.UNPAID, distance, type);
        policy.validate(restaurantId, address, order.getTotal());
        return saveStatusChange(null, order);
    }

    public Order getOrder(User user, String id) {
        if (user == null) {
            throw new IllegalArgumentException("Login is required");
        }
        requireId(id, "Order ID");
        Order order = orders.findById(id).orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (user.getRole() != Role.MANAGER && !order.getCustomerUsername().equals(user.getUsername())) {
            throw new IllegalArgumentException("Order belongs to another customer");
        }
        return order;
    }

    public Order cancelOrder(User customer, String id) {
        requireCustomer(customer);
        Order before = getOrder(customer, id);
        return saveStatusChange(before, before.cancel());
    }

    public Order confirmOrder(User manager, String id) {
        requireManager(manager);
        Order before = getOrder(manager, id);
        return saveStatusChange(before, before.confirm());
    }

    public Order markReady(User manager, String id) {
        requireManager(manager);
        Order before = getOrder(manager, id);
        return saveStatusChange(before, before.markReady());
    }

    private void requireManager(User user) {
        if (user == null || user.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Only a manager can update order status");
        }
    }

    public Order startPreparation(User manager, String id) {
        if (manager == null || manager.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Only a manager can start preparation");
        }
        Order before = getOrder(manager, id);
        return saveStatusChange(before, before.startPreparation());
    }

    public Order sendOutForDelivery(User manager, String id) {
        if (manager == null || manager.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Only a manager can send orders out for delivery");
        }
        Order before = getOrder(manager, id);
        return saveStatusChange(before, before.sendOutForDelivery());
    }

    public Order markDelivered(User manager, String id) {
        if (manager == null || manager.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Only a manager can mark orders delivered");
        }
        Order before = getOrder(manager, id);
        return saveStatusChange(before, before.markDelivered());
    }

    private Order saveStatusChange(Order before, Order after) {
        orders.save(after);
        events.publish(new OrderEvent(OrderEvent.Type.STATUS_CHANGED, after,
                before == null ? null : before.getStatus()));
        return after;
    }

    private void requireCustomer(User user) {
        if (user == null || user.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException("A customer login is required");
        }
    }

    private void requireId(String id, String field) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
