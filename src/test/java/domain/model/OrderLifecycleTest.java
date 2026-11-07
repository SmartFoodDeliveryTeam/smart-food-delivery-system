package domain.model;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderLifecycleTest {
    private Order order(OrderStatus status) {
        return new Order("O1", "c", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, 2)), status, "D1");
    }

    @Test
    void everyTransitionAcceptsOnlyItsImmediatePredecessor() {
        for (OrderStatus status : OrderStatus.values()) {
            Order order = order(status);
            if (status == OrderStatus.PENDING) assertEquals(OrderStatus.CONFIRMED, order.confirm().getStatus());
            else assertThrows(IllegalArgumentException.class, order::confirm);
            if (status == OrderStatus.CONFIRMED) assertEquals(OrderStatus.PREPARING, order.startPreparation().getStatus());
            else assertThrows(IllegalArgumentException.class, order::startPreparation);
            if (status == OrderStatus.PREPARING) assertEquals(OrderStatus.READY, order.markReady().getStatus());
            else assertThrows(IllegalArgumentException.class, order::markReady);
            if (status == OrderStatus.READY) assertEquals(OrderStatus.OUT_FOR_DELIVERY, order.sendOutForDelivery().getStatus());
            else assertThrows(IllegalArgumentException.class, order::sendOutForDelivery);
            if (status == OrderStatus.OUT_FOR_DELIVERY) assertEquals(OrderStatus.DELIVERED, order.markDelivered().getStatus());
            else assertThrows(IllegalArgumentException.class, order::markDelivered);
            if (status == OrderStatus.PENDING) assertEquals(OrderStatus.CANCELLED, order.cancel().getStatus());
            else assertThrows(IllegalArgumentException.class, order::cancel);
            assertEquals(status, order.getStatus());
        }
    }

    @Test
    void billAndPaymentRulesRejectInvalidOrTerminalChanges() {
        Bill bill = new Bill(new BigDecimal("20"), BigDecimal.TEN, BigDecimal.ZERO, "NORMAL");
        for (OrderStatus status : OrderStatus.values()) {
            Order order = order(status);
            if (status != OrderStatus.PENDING) {
                assertThrows(IllegalArgumentException.class, () -> order.withBill(bill, BigDecimal.ONE));
            }
        }
        Order priced = order(OrderStatus.PENDING).withBill(bill, BigDecimal.ONE);
        assertEquals(PaymentStatus.PAID, priced.markPaid().getPaymentStatus());
        assertThrows(IllegalArgumentException.class, () -> priced.withBill(bill, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> priced.cancel().markPaid());
        assertThrows(IllegalArgumentException.class, () -> priced.confirm().startPreparation().markReady()
                .sendOutForDelivery().markDelivered().markPaid());
        assertThrows(IllegalArgumentException.class, () -> order(OrderStatus.PENDING).withBill(
                new Bill(BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, "NORMAL"), BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> order(OrderStatus.PENDING).withBill(bill, BigDecimal.ONE.negate()));
        assertThrows(IllegalArgumentException.class, () -> order(OrderStatus.PENDING).withBill(bill, null));
    }
}
