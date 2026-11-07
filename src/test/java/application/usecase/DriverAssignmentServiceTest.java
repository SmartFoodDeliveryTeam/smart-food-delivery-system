package application.usecase;

import application.port.DriverRepository;
import application.port.NotificationService;
import application.port.OrderRepository;
import domain.model.*;
import domain.policy.DriverSelectionStrategy;
import domain.policy.NearestDriverStrategy;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DriverAssignmentServiceTest {
    @Mock DriverRepository drivers;
    @Mock OrderRepository orders;
    @Mock NotificationService notifications;
    @Mock DriverSelectionStrategy strategy;
    DriverAssignmentService service;
    final User manager = new User("manager", "password", Role.MANAGER);
    final User customer = new User("customer", "password", Role.CUSTOMER);
    final Driver available = new Driver("D1", "Ahmad", DriverStatus.AVAILABLE, "R1", BigDecimal.ONE, 5);

    @BeforeEach
    void setUp() {
        service = new DriverAssignmentService(drivers, orders,
                new OrderEventPublisher(List.of(new CustomerNotificationObserver(notifications))));
    }

    private Order pending() {
        return new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", new BigDecimal("18.00"), 2)), OrderStatus.PENDING);
    }

    @Test
    void delegatesSelectionSavesDriverAndThenNotifiesCustomer() {
        Order original = pending();
        when(orders.findById("O1")).thenReturn(Optional.of(original));
        when(drivers.findAll()).thenReturn(List.of(available));
        when(strategy.select("R1", List.of(available))).thenReturn(Optional.of(available));
        Order assigned = service.assignDriver(manager, "O1", strategy);
        assertEquals("D1", assigned.getDriverId());
        assertEquals(OrderStatus.PENDING, assigned.getStatus());
        assertNull(original.getDriverId());
        assertEquals(original.getTotal(), assigned.getTotal());
        assertEquals(original.getItems(), assigned.getItems());
        verify(strategy).select("R1", List.of(available));
        var sequence = inOrder(orders, notifications);
        sequence.verify(orders).findById("O1");
        sequence.verify(orders).save(assigned);
        sequence.verify(notifications).notifyCustomer("customer", "Driver D1 assigned to order O1");
        verifyNoMoreInteractions(notifications);
    }

    @Test
    void onlyManagerCanListOrAssignDrivers() {
        for (User user : new User[]{null, customer}) {
            assertThrows(IllegalArgumentException.class, () -> service.getDrivers(user));
            assertThrows(IllegalArgumentException.class, () -> service.assignDriver(user, "O1", strategy));
        }
        verifyNoInteractions(drivers, orders, notifications, strategy);
        when(drivers.findAll()).thenReturn(List.of(available));
        assertEquals(List.of(available), service.getDrivers(manager));
    }

    @Test
    void requiresAnExistingOrderAndASelectionStrategy() {
        for (String id : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> service.assignDriver(manager, id, strategy));
        }
        assertThrows(IllegalArgumentException.class, () -> service.assignDriver(manager, "O1", null));
        assertThrows(IllegalArgumentException.class, () -> service.assignDriver(manager, "missing", strategy));
        verifyNoInteractions(drivers, notifications, strategy);
        verify(orders, never()).save(any());
    }

    @Test
    void unavailableDriversAndEmptyCatalogNeverSaveOrNotify() {
        when(orders.findById("O1")).thenReturn(Optional.of(pending()));
        when(drivers.findAll()).thenReturn(List.of(available.withStatus(DriverStatus.BUSY))).thenReturn(List.of());
        for (int i = 0; i < 2; i++) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> service.assignDriver(manager, "O1", new NearestDriverStrategy()));
            assertEquals("No eligible driver is available", error.getMessage());
        }
        verify(orders, never()).save(any());
        verifyNoInteractions(notifications);
    }

    @Test
    void alreadyAssignedAndTerminalOrdersAreRejectedWithoutReadingCandidates() {
        for (Order order : List.of(pending().assignDriver("D1"), pending().cancel(),
                pending().assignDriver("D1").confirm().startPreparation().markReady().sendOutForDelivery().markDelivered())) {
            when(orders.findById("O1")).thenReturn(Optional.of(order));
            assertThrows(IllegalArgumentException.class, () -> service.assignDriver(manager, "O1", strategy));
        }
        verify(orders, never()).save(any());
        verifyNoInteractions(drivers, notifications, strategy);
    }

    @Test
    void faultyStrategyCannotAssignBusyForeignOrUnregisteredDriver() {
        when(orders.findById("O1")).thenReturn(Optional.of(pending()));
        Driver busy = available.withStatus(DriverStatus.BUSY);
        Driver foreign = new Driver("D3", "Other", DriverStatus.AVAILABLE, "R3", BigDecimal.ZERO, 0);
        when(drivers.findAll()).thenReturn(List.of(available, busy, foreign));
        for (Driver selected : List.of(busy, foreign,
                new Driver("missing", "Missing", DriverStatus.AVAILABLE, "R1", BigDecimal.ZERO, 0))) {
            when(strategy.select(eq("R1"), anyList())).thenReturn(Optional.of(selected));
            assertThrows(IllegalArgumentException.class, () -> service.assignDriver(manager, "O1", strategy));
        }
        verify(orders, never()).save(any());
        verifyNoInteractions(notifications);
    }

    @Test
    void failedStorageDoesNotSendSuccessNotification() {
        when(orders.findById("O1")).thenReturn(Optional.of(pending()));
        when(drivers.findAll()).thenReturn(List.of(available));
        doThrow(new IllegalStateException("Disk unavailable")).when(orders).save(any());
        assertThrows(IllegalStateException.class,
                () -> service.assignDriver(manager, "O1", new NearestDriverStrategy()));
        verifyNoInteractions(notifications);
    }
}
