package application.usecase;

import application.port.DriverRepository;
import application.port.OrderRepository;
import domain.model.Driver;
import domain.model.Order;
import domain.model.OrderEvent;
import domain.model.Role;
import domain.model.User;
import domain.policy.DriverSelectionStrategy;
import java.util.List;

public class DriverAssignmentService {
    private final DriverRepository drivers;
    private final OrderRepository orders;
    private final OrderEventPublisher events;

    public DriverAssignmentService(DriverRepository drivers, OrderRepository orders, OrderEventPublisher events) {
        this.drivers = drivers;
        this.orders = orders;
        this.events = events;
    }

    public List<Driver> getDrivers(User manager) {
        requireManager(manager);
        return drivers.findAll();
    }

    public Order assignDriver(User manager, String orderId, DriverSelectionStrategy strategy) {
        requireManager(manager);
        if (orderId == null || orderId.isBlank() || strategy == null) {
            throw new IllegalArgumentException("Order ID and driver selection strategy are required");
        }
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (!order.canAssignDriver()) {
            throw new IllegalArgumentException("Order already has a driver or does not accept assignment");
        }
        List<Driver> candidates = drivers.findAll().stream().filter(driver -> driver.type().supports(order)).toList();
        Driver selected = strategy.select(order.getRestaurantId(), candidates)
                .orElseThrow(() -> new IllegalArgumentException("No eligible driver is available"));
        if (!candidates.contains(selected) || !selected.canServe(order.getRestaurantId())) {
            throw new IllegalArgumentException("Selected driver is not eligible for this order");
        }
        Order assigned = order.assignDriver(selected.id());
        orders.save(assigned);
        events.publish(new OrderEvent(OrderEvent.Type.DRIVER_ASSIGNED, assigned, order.getStatus()));
        return assigned;
    }

    private void requireManager(User user) {
        if (user == null || user.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Only a manager can manage drivers");
        }
    }
}
