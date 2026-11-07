package application.usecase;

import application.port.EmailSender;
import application.port.UserRepository;
import domain.model.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailNotificationServiceTest {
    @Test
    void sendsToConfiguredCustomerAddressInsteadOfTheirUsername() {
        UserRepository users = mock(UserRepository.class);
        EmailSender sender = mock(EmailSender.class);
        when(users.findByUsername("customer")).thenReturn(Optional.of(
                new User("customer", "password", Role.CUSTOMER, "customer@example.test")));
        new EmailNotificationService(users, sender).notifyCustomer("customer", "Order O1 has been delivered");
        verify(sender).sendEmail("customer@example.test", "Smart Food Delivery - Order update", "Order O1 has been delivered");
        verifyNoMoreInteractions(sender);
    }

    @Test
    void missingCustomerOrEmailDoesNotAttemptSending() {
        UserRepository users = mock(UserRepository.class);
        EmailSender sender = mock(EmailSender.class);
        when(users.findByUsername("customer")).thenReturn(Optional.of(new User("customer", "password", Role.CUSTOMER)));
        EmailNotificationService service = new EmailNotificationService(users, sender);
        assertThrows(IllegalStateException.class, () -> service.notifyCustomer("missing", "Message"));
        assertThrows(IllegalStateException.class, () -> service.notifyCustomer("customer", "Message"));
        verifyNoInteractions(sender);
    }

    @Test
    void observerRoutesAssignmentAndDeliveryEventsThroughTheEmailService() {
        UserRepository users = mock(UserRepository.class);
        EmailSender sender = mock(EmailSender.class);
        when(users.findByUsername("customer")).thenReturn(Optional.of(
                new User("customer", "password", Role.CUSTOMER, "customer@example.test")));
        CustomerNotificationObserver observer = new CustomerNotificationObserver(new EmailNotificationService(users, sender));
        Order order = new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, 2)), OrderStatus.PENDING, "D1");
        observer.onOrderEvent(new OrderEvent(OrderEvent.Type.DRIVER_ASSIGNED, order, order.getStatus()));
        Order out = order.confirm().startPreparation().markReady().sendOutForDelivery();
        observer.onOrderEvent(new OrderEvent(OrderEvent.Type.STATUS_CHANGED, out, OrderStatus.PREPARING));
        observer.onOrderEvent(new OrderEvent(OrderEvent.Type.STATUS_CHANGED, out.markDelivered(), OrderStatus.OUT_FOR_DELIVERY));
        verify(sender).sendEmail("customer@example.test", "Smart Food Delivery - Order update", "Driver D1 assigned to order O1");
        verify(sender).sendEmail("customer@example.test", "Smart Food Delivery - Order update", "Order O1 is out for delivery");
        verify(sender).sendEmail("customer@example.test", "Smart Food Delivery - Order update", "Order O1 has been delivered");
    }
}
