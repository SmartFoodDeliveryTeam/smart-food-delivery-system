package domain.model;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import static org.junit.jupiter.api.Assertions.*;

class OrderDeliveryTest {
    private Order pending() {
        return new Order("O1", "customer", "R1", "Nablus;Street;12",
                List.of(new OrderItem("M1", "Meal", new BigDecimal("18.00"), 2)), OrderStatus.PENDING);
    }

    @Test
    void assignmentAndDeliveryPreserveOriginalSnapshots() {
        Order pending = pending();
        assertTrue(pending.canAssignDriver());
        assertFalse(pending.hasActiveDriverAssignment());
        Order assigned = pending.assignDriver("D1");
        assertNull(pending.getDriverId());
        assertEquals("D1", assigned.getDriverId());
        assertFalse(assigned.canAssignDriver());
        assertTrue(assigned.hasActiveDriverAssignment());
        Order preparing = assigned.confirm().startPreparation();
        Order out = preparing.markReady().sendOutForDelivery();
        Order delivered = out.markDelivered();
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, out.getStatus());
        assertEquals(OrderStatus.DELIVERED, delivered.getStatus());
        assertTrue(out.hasActiveDriverAssignment());
        assertFalse(delivered.hasActiveDriverAssignment());
        assertEquals("D1", delivered.getDriverId());
        assertEquals(pending.getItems(), delivered.getItems());
        assertEquals(pending.getTotal(), delivered.getTotal());
        assertEquals(pending.getId(), delivered.getId());
        assertEquals(pending.getCustomerUsername(), delivered.getCustomerUsername());
        assertEquals(pending.getRestaurantId(), delivered.getRestaurantId());
        assertEquals(pending.getDeliveryAddress(), delivered.getDeliveryAddress());
    }

    @Test
    void preparingOrderCanBeAssignedAndCancellationReleasesPendingAssignment() {
        assertEquals("D2", pending().confirm().startPreparation().assignDriver("D2").getDriverId());
        Order cancelled = pending().assignDriver("D1").cancel();
        assertEquals("D1", cancelled.getDriverId());
        assertFalse(cancelled.hasActiveDriverAssignment());
        assertFalse(cancelled.canAssignDriver());
    }

    @Test
    void missingOrRepeatedAssignmentIsRejected() {
        Order pending = pending();
        for (String id : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> pending.assignDriver(id));
        }
        assertThrows(IllegalArgumentException.class, () -> pending.assignDriver("D1").assignDriver("D2"));
        for (String id : new String[]{"", " "}) {
            assertThrows(IllegalArgumentException.class, () -> new Order("O1", "c", "R1", "address",
                    pending.getItems(), OrderStatus.PENDING, id));
        }
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void invalidOperationsLeaveEveryStateUnchanged(OrderStatus status) {
        Order order = new Order("O1", "customer", "R1", "Nablus;Street;12", pending().getItems(), status, "D1");
        if (status != OrderStatus.PENDING) {
            assertThrows(IllegalArgumentException.class, order::cancel);
        }
        if (status != OrderStatus.CONFIRMED) {
            assertThrows(IllegalArgumentException.class, order::startPreparation);
        }
        if (status != OrderStatus.READY) {
            assertThrows(IllegalArgumentException.class, order::sendOutForDelivery);
        }
        if (status != OrderStatus.OUT_FOR_DELIVERY) {
            assertThrows(IllegalArgumentException.class, order::markDelivered);
        }
        assertThrows(IllegalArgumentException.class, () -> order.assignDriver("D2"));
        assertEquals(status, order.getStatus());
        assertEquals("D1", order.getDriverId());
        assertEquals(pending().getTotal(), order.getTotal());
    }

    @Test
    void unassignedOrderCannotLeaveAndTerminalOrdersCannotReceiveDrivers() {
        assertThrows(IllegalArgumentException.class, () -> pending().confirm().startPreparation().markReady().sendOutForDelivery());
        assertThrows(IllegalArgumentException.class, () -> pending().cancel().assignDriver("D1"));
        for (OrderStatus status : List.of(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED)) {
            assertThrows(IllegalArgumentException.class, () -> new Order("O1", "c", "R1", "address", pending().getItems(), status));
        }
    }
}
