package application.usecase;

import application.port.NotificationService;
import application.port.OrderObserver;
import domain.model.Order;
import domain.model.OrderEvent;

public class CustomerNotificationObserver implements OrderObserver {
    private final NotificationService notifications;

    public CustomerNotificationObserver(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Override
    public void onOrderEvent(OrderEvent event) {
        Order order = event.order();
        String message;
        if (event.type() == OrderEvent.Type.DRIVER_ASSIGNED) {
            message = "Driver " + order.getDriverId() + " assigned to order " + order.getId();
        } else {
            if (event.previousStatus() == order.getStatus()) {
                return;
            }
            message = switch (order.getStatus()) {
                case OUT_FOR_DELIVERY -> "Order " + order.getId() + " is out for delivery";
                case DELIVERED -> "Order " + order.getId() + " has been delivered";
                default -> "Order " + order.getId() + " status: " + order.getStatus();
            };
        }
        notifications.notifyCustomer(order.getCustomerUsername(), message);
    }
}
