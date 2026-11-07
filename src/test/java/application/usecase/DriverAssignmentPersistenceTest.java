package application.usecase;

import application.port.NotificationService;
import domain.model.*;
import domain.policy.DeliveryPolicy;
import domain.policy.FastestDriverStrategy;
import domain.policy.NearestDriverStrategy;
import infrastructure.persistence.FileDriverRepository;
import infrastructure.persistence.FileOrderRepository;
import infrastructure.persistence.FileRestaurantRepository;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DriverAssignmentPersistenceTest {
    @TempDir Path directory;
    @Mock NotificationService notifications;
    FileOrderRepository orders;
    FileDriverRepository drivers;
    OrderService service;
    DriverAssignmentService assignments;
    final User customer = new User("customer", "password", Role.CUSTOMER);
    final User manager = new User("manager", "password", Role.MANAGER);

    @BeforeEach
    void setUp() throws Exception {
        Files.writeString(directory.resolve("restaurants.txt"), "R1|Kitchen|true\n");
        Files.writeString(directory.resolve("menu-items.txt"), "R1|M1|Meal|18.00|true\n");
        Files.writeString(directory.resolve("drivers.txt"),
                "D1|Ahmad|AVAILABLE|R1|1.20|8\nD2|Omar|AVAILABLE|R1|3.00|4\nD3|Other|AVAILABLE|R3|0|0\n");
        orders = new FileOrderRepository(directory.resolve("orders.txt"));
        drivers = new FileDriverRepository(directory.resolve("drivers.txt"), orders);
        OrderEventPublisher events = new OrderEventPublisher(List.of(new CustomerNotificationObserver(notifications)));
        service = new OrderService(new FileRestaurantRepository(directory.resolve("restaurants.txt"),
                directory.resolve("menu-items.txt")), orders,
                new DeliveryPolicy("Nablus", Set.of("R1"), new BigDecimal("20.00")), events);
        assignments = new DriverAssignmentService(drivers, orders, events);
    }

    private Order createOrder() {
        return service.placeOrder(customer, "R1", Map.of("M1", 2), "Nablus;Street;12");
    }

    @Test
    void driverCannotBeDoubleBookedAndBusyStateSurvivesRestart() throws Exception {
        Order first = createOrder();
        Order second = createOrder();
        Order third = createOrder();
        Order assigned = assignments.assignDriver(manager, first.getId(), new NearestDriverStrategy());
        assertEquals("D1", assigned.getDriverId());
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(0).status());
        FileOrderRepository restartedOrders = new FileOrderRepository(directory.resolve("orders.txt"));
        FileDriverRepository restartedDrivers = new FileDriverRepository(directory.resolve("drivers.txt"), restartedOrders);
        DriverAssignmentService restarted = new DriverAssignmentService(restartedDrivers, restartedOrders,
                new OrderEventPublisher(List.of(new CustomerNotificationObserver(notifications))));
        assertEquals("D1", restartedOrders.findById(first.getId()).orElseThrow().getDriverId());
        assertEquals("D2", restarted.assignDriver(manager, second.getId(), new FastestDriverStrategy()).getDriverId());
        String before = Files.readString(directory.resolve("orders.txt"));
        clearInvocations(notifications);
        assertThrows(IllegalArgumentException.class,
                () -> restarted.assignDriver(manager, third.getId(), new NearestDriverStrategy()));
        assertEquals(before, Files.readString(directory.resolve("orders.txt")));
        verifyNoInteractions(notifications);
    }

    @Test
    void cancellingPendingOrderMakesItsDriverAvailableForAnotherOrder() {
        Order first = createOrder();
        assignments.assignDriver(manager, first.getId(), new FastestDriverStrategy());
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(1).status());
        service.cancelOrder(customer, first.getId());
        assertEquals(DriverStatus.AVAILABLE, drivers.findAll().get(1).status());
        assertEquals("D2", orders.findById(first.getId()).orElseThrow().getDriverId());
        assertEquals("D2", assignments.assignDriver(manager, createOrder().getId(), new FastestDriverStrategy()).getDriverId());
    }

    @Test
    void deliveryFlowNotifiesCustomerAndReleasesDriverOnlyAtDelivery() throws Exception {
        Order created = createOrder();
        String id = created.getId();
        assignments.assignDriver(manager, id, new NearestDriverStrategy());
        verify(notifications).notifyCustomer("customer", "Driver D1 assigned to order " + id);
        service.confirmOrder(manager, id);
        service.startPreparation(manager, id);
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(0).status());
        service.markReady(manager, id);
        service.sendOutForDelivery(manager, id);
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(0).status());
        verify(notifications).notifyCustomer("customer", "Order " + id + " is out for delivery");
        Order delivered = service.markDelivered(manager, id);
        assertEquals(DriverStatus.AVAILABLE, drivers.findAll().get(0).status());
        verify(notifications).notifyCustomer("customer", "Order " + id + " has been delivered");
        assertEquals(created.getTotal(), delivered.getTotal());
        assertEquals(created.getItems(), delivered.getItems());
        String before = Files.readString(directory.resolve("orders.txt"));
        clearInvocations(notifications);
        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(customer, id));
        assertThrows(IllegalArgumentException.class, () -> service.markDelivered(manager, id));
        assertThrows(IllegalArgumentException.class, () -> service.sendOutForDelivery(manager, id));
        assertThrows(IllegalArgumentException.class, () -> service.startPreparation(manager, id));
        assertEquals(before, Files.readString(directory.resolve("orders.txt")));
        verifyNoInteractions(notifications);
    }
}
