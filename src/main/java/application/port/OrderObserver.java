package application.port;

import domain.model.OrderEvent;

public interface OrderObserver {
    void onOrderEvent(OrderEvent event);
}
