package application.usecase;

import application.port.NotificationService;
import application.port.OrderObserver;
import application.port.OrderRepository;
import application.port.RestaurantRepository;
import domain.model.*;
import domain.policy.DeliveryPolicy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderNotificationTest {
    @Mock OrderRepository orders;
    @Mock RestaurantRepository restaurants;
    @Mock NotificationService notifications;
    OrderService service;
    final User manager = new User("manager", "password", Role.MANAGER);
    final User customer = new User("customer", "password", Role.CUSTOMER);

    @BeforeEach
    void setUp() {
        service = new OrderService(restaurants, orders, new DeliveryPolicy("Nablus", Set.of("R1"), BigDecimal.ZERO),
                new OrderEventPublisher(List.of(new CustomerNotificationObserver(notifications))));
    }

    private Order order(OrderStatus status) {
        return new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, 2)), status, "D1");
    }

    @Test
    void creationNotifiesPendingOnlyAfterSave() {
        when(restaurants.findById("R1")).thenReturn(Optional.of(new Restaurant("R1", "Kitchen", true,
                List.of(new MenuItem("M1", "Meal", BigDecimal.TEN, true)))));
        Order created = service.placeOrder(customer, "R1", Map.of("M1", 2), "Nablus;Street;1");
        var sequence = inOrder(orders, notifications);
        sequence.verify(orders).save(created);
        sequence.verify(notifications).notifyCustomer("customer", "Order " + created.getId() + " status: PENDING");
    }

    @Test
    void cancellationAndPreparationNotifyTheActualStatusChange() {
        when(orders.findById("O1")).thenReturn(Optional.of(order(OrderStatus.PENDING)));
        Order cancelled = service.cancelOrder(customer, "O1");
        verify(orders).save(cancelled);
        verify(notifications).notifyCustomer("customer", "Order O1 status: CANCELLED");
        when(orders.findById("O1")).thenReturn(Optional.of(order(OrderStatus.CONFIRMED)));
        Order preparing = service.startPreparation(manager, "O1");
        verify(orders).save(preparing);
        verify(notifications).notifyCustomer("customer", "Order O1 status: PREPARING");
    }

    @Test
    void outForDeliveryAndDeliveredNotifyAfterTheirStatusesAreSaved() {
        when(orders.findById("O1")).thenReturn(Optional.of(order(OrderStatus.READY)));
        Order out = service.sendOutForDelivery(manager, "O1");
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, out.getStatus());
        var sequence = inOrder(orders, notifications);
        sequence.verify(orders).findById("O1");
        sequence.verify(orders).save(out);
        sequence.verify(notifications).notifyCustomer("customer", "Order O1 is out for delivery");
        clearInvocations(orders, notifications);
        when(orders.findById("O1")).thenReturn(Optional.of(out));
        Order delivered = service.markDelivered(manager, "O1");
        assertEquals(OrderStatus.DELIVERED, delivered.getStatus());
        sequence = inOrder(orders, notifications);
        sequence.verify(orders).findById("O1");
        sequence.verify(orders).save(delivered);
        sequence.verify(notifications).notifyCustomer("customer", "Order O1 has been delivered");
    }

    @Test
    void deliveryOperationsRequireManager() {
        for (User user : new User[]{null, customer}) {
            assertThrows(IllegalArgumentException.class, () -> service.sendOutForDelivery(user, "O1"));
            assertThrows(IllegalArgumentException.class, () -> service.markDelivered(user, "O1"));
        }
        verifyNoInteractions(orders, notifications);
    }

    @Test
    void missingOrdersInvalidTransitionsAndFailedSavesNeverNotify() {
        assertThrows(IllegalArgumentException.class, () -> service.markDelivered(manager, "missing"));
        when(orders.findById("O1")).thenReturn(Optional.of(order(OrderStatus.PENDING)));
        assertThrows(IllegalArgumentException.class, () -> service.sendOutForDelivery(manager, "O1"));
        assertThrows(IllegalArgumentException.class, () -> service.markDelivered(manager, "O1"));
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, "R1", Map.of(), "Nablus;Street;1"));
        verify(orders, never()).save(any());
        when(orders.findById("O1")).thenReturn(Optional.of(order(OrderStatus.READY)));
        doThrow(new IllegalStateException("Disk unavailable")).when(orders).save(any());
        assertThrows(IllegalStateException.class, () -> service.sendOutForDelivery(manager, "O1"));
        verifyNoInteractions(notifications);
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void unchangedStatusesDoNotSendDuplicateNotifications(OrderStatus status) {
        new CustomerNotificationObserver(notifications).onOrderEvent(
                new OrderEvent(OrderEvent.Type.STATUS_CHANGED, order(status), status));
        verifyNoInteractions(notifications);
    }

    @Test
    void publisherKeepsObserversAndIsolatesAFailedNotification() {
        OrderObserver failed = mock(OrderObserver.class);
        OrderObserver healthy = mock(OrderObserver.class);
        List<OrderObserver> observers = new ArrayList<>(List.of(failed, healthy));
        OrderEventPublisher publisher = new OrderEventPublisher(observers);
        observers.clear();
        OrderEvent event = new OrderEvent(OrderEvent.Type.STATUS_CHANGED, order(OrderStatus.PREPARING), OrderStatus.PENDING);
        doThrow(new IllegalStateException("Notification unavailable")).when(failed).onOrderEvent(event);
        var logger = java.util.logging.Logger.getLogger(OrderEventPublisher.class.getName());
        var previousLevel = logger.getLevel();
        try {
            logger.setLevel(java.util.logging.Level.OFF);
            assertDoesNotThrow(() -> publisher.publish(event));
        } finally {
            logger.setLevel(previousLevel);
        }
        verify(failed).onOrderEvent(event);
        verify(healthy).onOrderEvent(event);
    }

    @Test
    void invalidEventsCannotBeConstructed() {
        assertThrows(NullPointerException.class, () -> new OrderEvent(null, order(OrderStatus.PENDING), null));
        assertThrows(NullPointerException.class, () -> new OrderEvent(OrderEvent.Type.STATUS_CHANGED, null, null));
    }
}
