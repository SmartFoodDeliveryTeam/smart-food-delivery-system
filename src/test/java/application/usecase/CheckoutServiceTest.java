package application.usecase;

import application.port.OrderRepository;
import application.port.PaymentService;
import domain.model.*;
import domain.policy.*;
import infrastructure.payment.CashPaymentService;
import infrastructure.persistence.FileOrderRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CheckoutServiceTest {
    @TempDir Path directory;
    private final User customer = new User("customer", "password", Role.CUSTOMER);

    private Order pending() {
        return new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", new BigDecimal("20.00"), 2)), OrderStatus.PENDING);
    }

    @Test
    void billAndPaymentSurviveRestartWithoutChangingSubtotal() {
        Path path = directory.resolve("orders.txt");
        OrderRepository orders = new FileOrderRepository(path);
        orders.save(pending());
        CheckoutService checkout = new CheckoutService(orders, DeliveryPricingStrategy.perKm(BigDecimal.valueOf(2)),
                new CashPaymentService());
        Order priced = checkout.priceOrder(customer, "O1", BigDecimal.valueOf(3),
                PricingStrategy.promotional(DiscountStrategy.percentage(BigDecimal.TEN)));
        assertEquals(new BigDecimal("42.00"), priced.getBill().total());
        assertEquals(new BigDecimal("40.00"), priced.getTotal());
        checkout.payCash(customer, "O1", new BigDecimal("50.00"));
        Order restored = new FileOrderRepository(path).findById("O1").orElseThrow();
        assertEquals(priced.getBill(), restored.getBill());
        assertEquals(PaymentStatus.PAID, restored.getPaymentStatus());
        assertEquals(BigDecimal.valueOf(3), restored.getDistanceKm());
        assertThrows(IllegalArgumentException.class, () -> checkout.payCash(customer, "O1", BigDecimal.valueOf(50)));
        assertThrows(IllegalArgumentException.class,
                () -> checkout.priceOrder(customer, "O1", BigDecimal.ONE, PricingStrategy.NORMAL));
    }

    @Test
    void rejectedPaymentsAreNotSavedAndGatewayIsMocked() {
        OrderRepository orders = mock(OrderRepository.class);
        PaymentService payments = mock(PaymentService.class);
        Order priced = pending().withBill(PricingStrategy.NORMAL.calculate(pending().getTotal(), BigDecimal.TEN), BigDecimal.ONE);
        when(orders.findById("O1")).thenReturn(Optional.of(priced));
        CheckoutService checkout = new CheckoutService(orders, DeliveryPricingStrategy.perKm(BigDecimal.ONE), payments);
        for (BigDecimal cash : new BigDecimal[]{null, BigDecimal.ONE, BigDecimal.ONE.negate(), new BigDecimal("50.001")}) {
            assertThrows(IllegalArgumentException.class, () -> checkout.payCash(customer, "O1", cash));
        }
        verifyNoInteractions(payments);
        assertThrows(IllegalArgumentException.class, () -> checkout.payCash(customer, "O1", BigDecimal.valueOf(50)));
        verify(orders, never()).save(any());
        when(payments.pay("O1", new BigDecimal("50.00"), BigDecimal.valueOf(50))).thenReturn(true);
        assertEquals(PaymentStatus.PAID, checkout.payCash(customer, "O1", BigDecimal.valueOf(50)).getPaymentStatus());
        verify(orders).save(any(Order.class));
    }

    @Test
    void checkoutChecksOwnershipRoleAndInputs() {
        OrderRepository orders = mock(OrderRepository.class);
        when(orders.findById("O1")).thenReturn(Optional.of(pending()));
        CheckoutService checkout = new CheckoutService(orders, DeliveryPricingStrategy.perKm(BigDecimal.ONE), mock(PaymentService.class));
        for (User user : new User[]{null, new User("manager", "pw", Role.MANAGER), new User("other", "pw", Role.CUSTOMER)}) {
            assertThrows(IllegalArgumentException.class, () -> checkout.priceOrder(user, "O1", BigDecimal.ONE, PricingStrategy.NORMAL));
        }
        for (String id : new String[]{null, "", "missing"}) {
            assertThrows(IllegalArgumentException.class, () -> checkout.priceOrder(customer, id, BigDecimal.ONE, PricingStrategy.NORMAL));
        }
        assertThrows(IllegalArgumentException.class, () -> checkout.priceOrder(customer, "O1", BigDecimal.ONE, null));
        assertThrows(IllegalArgumentException.class, () -> checkout.payCash(customer, "O1", BigDecimal.TEN));
        verify(orders, never()).save(any());
    }
}
