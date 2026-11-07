package infrastructure.notification;

import application.port.OrderObserver;
import domain.model.Order;
import domain.model.OrderEvent;

public class OperationsNotificationObserver implements OrderObserver {
    @Override
    public void onOrderEvent(OrderEvent event) {
        Order order = event.order();
        if (event.type() == OrderEvent.Type.STATUS_CHANGED && event.previousStatus() == order.getStatus()) {
            return;
        }
        String message = "Order " + order.getId() + ": " + order.getStatus();
        System.out.println("Notification to restaurant " + order.getRestaurantId() + ": " + message);
        if (order.getDriverId() != null) {
            System.out.println("Notification to driver " + order.getDriverId() + ": " + message);
        }
    }
}
