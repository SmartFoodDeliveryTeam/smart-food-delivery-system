package application.usecase;

import application.port.OrderObserver;
import domain.model.OrderEvent;
import java.util.List;

public final class OrderEventPublisher {
    private final List<OrderObserver> observers;

    public OrderEventPublisher(List<OrderObserver> observers) {
        this.observers = List.copyOf(observers);
    }

    public void publish(OrderEvent event) {
        for (OrderObserver observer : observers) {
            try {
                observer.onOrderEvent(event);
            } catch (RuntimeException e) {
                System.getLogger(OrderEventPublisher.class.getName()).log(System.Logger.Level.WARNING,
                        "Notification failed for saved order " + event.order().getId(), e);
            }
        }
    }
}
