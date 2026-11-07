package application.usecase;

import application.port.*;
import domain.model.*;
import domain.policy.*;
import infrastructure.persistence.*;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.Clock;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TypedOrderServiceTest {
    @TempDir Path directory;
    private final User customer = new User("customer", "password", Role.CUSTOMER);
    private final User manager = new User("manager", "password", Role.MANAGER);

    @Test
    void scheduledOrderUsesMockTimeAndRejectsPastBeforePersistence() {
        Instant now = Instant.parse("2026-11-07T10:00:00Z");
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(now);
        OrderRepository orders = mock(OrderRepository.class);
        RestaurantRepository restaurants = mock(RestaurantRepository.class);
        when(restaurants.findById("R1")).thenReturn(Optional.of(new Restaurant("R1", "Kitchen", true,
                List.of(new MenuItem("M1", "Meal", BigDecimal.TEN, true)))));
        OrderService service = new OrderService(restaurants, orders,
                new DeliveryPolicy("Nablus", Set.of("R1"), BigDecimal.TEN), new OrderEventPublisher(List.of()), clock);
        for (Instant invalid : new Instant[]{now, now.minusSeconds(1)}) {
            assertThrows(IllegalArgumentException.class, () -> service.placeOrder(customer, "R1", Map.of("M1", 2),
                    "Nablus;Street;1", new ScheduledOrder(invalid), BigDecimal.ONE));
        }
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(customer, "R1", Map.of("M1", 2),
                "Nablus;Street;1", null, BigDecimal.ONE));
        verify(orders, never()).save(any());
        Order scheduled = service.placeOrder(customer, "R1", Map.of("M1", 2), "Nablus;Street;1",
                new ScheduledOrder(now.plusSeconds(1)), BigDecimal.ONE);
        assertEquals(now.plusSeconds(1), scheduled.getType().scheduledTime());
        verify(orders).save(scheduled);
        verify(clock, times(3)).instant();
    }

    @Test
    void typedOrdersAndDriversSurviveRestartAndOnlyEligibleDriversAreSelected() throws Exception {
        Path file = directory.resolve("orders.txt");
        FileOrderRepository orders = new FileOrderRepository(file);
        Order order = new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, 40)), OrderStatus.PENDING,
                null, null, PaymentStatus.UNPAID, new BigDecimal("25"), new ExpressOrder());
        orders.save(order);
        Path driverFile = directory.resolve("drivers.txt");
        Files.writeString(driverFile, "B|Bike|AVAILABLE|R1|0|1|BICYCLE|\nM|Moto|AVAILABLE|R1|1|2|MOTORCYCLE|\n"
                + "E|Electric|AVAILABLE|R1|2|3|ELECTRIC|24\nC|Car|AVAILABLE|R1|3|4|CAR|\n");
        FileDriverRepository drivers = new FileDriverRepository(driverFile, orders);
        assertEquals(4, drivers.findAll().size());
        assertEquals("C", new DriverAssignmentService(drivers, orders, new OrderEventPublisher(List.of()))
                .assignDriver(manager, "O1", new NearestDriverStrategy()).getDriverId());
        Order restored = new FileOrderRepository(file).findById("O1").orElseThrow();
        assertEquals("EXPRESS", restored.getType().name());
        assertEquals(new BigDecimal("25"), restored.getDistanceKm());
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(3).status());
        Instant past = Instant.parse("2020-01-01T00:00:00Z");
        Order scheduled = new Order("O2", "customer", "R1", "address", order.getItems(), OrderStatus.PENDING,
                null, null, PaymentStatus.UNPAID, BigDecimal.ONE, new ScheduledOrder(past));
        orders.save(scheduled);
        assertEquals(past, new FileOrderRepository(file).findById("O2").orElseThrow().getType().scheduledTime());
        Files.writeString(driverFile, "X|Unknown|AVAILABLE|R1|1|1|PLANE|\n");
        assertThrows(IllegalStateException.class, drivers::findAll);
    }

    @Test
    void expressFeeIsChargedOnceAndAssignedDistanceCannotChange() {
        OrderRepository orders = mock(OrderRepository.class);
        Order express = new Order("O1", "customer", "R1", "address",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, 2)), OrderStatus.PENDING,
                null, null, PaymentStatus.UNPAID, BigDecimal.ONE, new ExpressOrder());
        when(orders.findById("O1")).thenReturn(Optional.of(express));
        CheckoutService checkout = new CheckoutService(orders, DeliveryPricingStrategy.perKm(BigDecimal.valueOf(2)), mock(PaymentService.class));
        assertEquals(new BigDecimal("27.00"), checkout.priceOrder(customer, "O1", BigDecimal.ONE, PricingStrategy.NORMAL).getBill().total());
        assertEquals(new BigDecimal("27.00"), checkout.priceOrder(customer, "O1", BigDecimal.ONE, PricingStrategy.EXPRESS).getBill().total());
        when(orders.findById("O1")).thenReturn(Optional.of(express.assignDriver("D1")));
        assertThrows(IllegalArgumentException.class, () -> checkout.priceOrder(customer, "O1", BigDecimal.TEN, PricingStrategy.NORMAL));
        assertEquals(new BigDecimal("27.00"), checkout.priceOrder(customer, "O1", BigDecimal.ONE, PricingStrategy.NORMAL).getBill().total());
    }
}
