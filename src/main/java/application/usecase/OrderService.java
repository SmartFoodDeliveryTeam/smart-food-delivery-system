package application.usecase;

import application.port.OrderRepository;
import application.port.RestaurantRepository;
import domain.model.MenuItem;
import domain.model.Order;
import domain.model.OrderItem;
import domain.model.OrderStatus;
import domain.model.Restaurant;
import domain.model.Role;
import domain.model.User;
import domain.policy.DeliveryPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class OrderService {
    private final RestaurantRepository restaurants;
    private final OrderRepository orders;
    private final DeliveryPolicy policy;

    public OrderService(RestaurantRepository restaurants, OrderRepository orders, DeliveryPolicy policy) {
        this.restaurants = restaurants;
        this.orders = orders;
        this.policy = policy;
    }

    public Order placeOrder(User customer, String restaurantId, Map<String, Integer> quantities, String address) {
        requireCustomer(customer);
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
                address, items, OrderStatus.PENDING);
        policy.validate(restaurantId, address, order.getTotal());
        orders.save(order);
        return order;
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
        Order cancelled = getOrder(customer, id).cancel();
        orders.save(cancelled);
        return cancelled;
    }

    public Order startPreparation(User manager, String id) {
        if (manager == null || manager.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Only a manager can start preparation");
        }
        Order preparing = getOrder(manager, id).startPreparation();
        orders.save(preparing);
        return preparing;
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
