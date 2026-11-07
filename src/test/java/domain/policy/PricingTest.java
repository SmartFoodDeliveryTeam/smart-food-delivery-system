package domain.policy;

import domain.model.Bill;
import infrastructure.payment.CashPaymentService;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PricingTest {
    @Test
    void strategiesProduceExactFinalBills() {
        BigDecimal subtotal = new BigDecimal("40.00");
        BigDecimal fee = DeliveryPricingStrategy.perKm(new BigDecimal("2.00")).calculate(new BigDecimal("3.50"));
        assertEquals(new BigDecimal("7.00"), fee);
        assertEquals(new BigDecimal("47.00"), PricingStrategy.NORMAL.calculate(subtotal, fee).total());
        assertEquals(new BigDecimal("50.50"), PricingStrategy.PEAK_HOUR.calculate(subtotal, fee).total());
        assertEquals(new BigDecimal("52.00"), PricingStrategy.EXPRESS.calculate(subtotal, fee).total());
        assertEquals(new BigDecimal("43.00"), PricingStrategy.promotional(DiscountStrategy.percentage(BigDecimal.TEN)).calculate(subtotal, fee).total());
        assertEquals(new BigDecimal("0.00"), DiscountStrategy.percentage(BigDecimal.ZERO).calculate(subtotal));
        assertEquals(subtotal, DiscountStrategy.percentage(new BigDecimal("100")).calculate(subtotal));
    }

    @Test
    void invalidAmountsAreRejected() {
        for (BigDecimal amount : new BigDecimal[]{null, BigDecimal.ONE.negate()}) {
            assertThrows(IllegalArgumentException.class, () -> DeliveryPricingStrategy.perKm(amount));
            assertThrows(IllegalArgumentException.class, () -> DeliveryPricingStrategy.perKm(BigDecimal.ONE).calculate(amount));
            assertThrows(IllegalArgumentException.class, () -> DiscountStrategy.percentage(amount));
            assertThrows(IllegalArgumentException.class, () -> DiscountStrategy.percentage(BigDecimal.TEN).calculate(amount));
            assertThrows(IllegalArgumentException.class, () -> new Bill(amount, BigDecimal.ZERO, BigDecimal.ZERO, "NORMAL"));
            assertThrows(IllegalArgumentException.class, () -> new Bill(BigDecimal.TEN, amount, BigDecimal.ZERO, "NORMAL"));
            assertThrows(IllegalArgumentException.class, () -> new Bill(BigDecimal.TEN, BigDecimal.ZERO, amount, "NORMAL"));
        }
        assertThrows(IllegalArgumentException.class, () -> DiscountStrategy.percentage(new BigDecimal("101")));
        assertThrows(IllegalArgumentException.class, () -> new Bill(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE, "NORMAL"));
        for (String name : new String[]{null, " "}) {
            assertThrows(IllegalArgumentException.class, () -> new Bill(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, name));
        }
    }

    @Test
    void cashRequiresValidAmountAndSufficientTender() {
        CashPaymentService cash = new CashPaymentService();
        assertTrue(cash.pay("O1", BigDecimal.TEN, BigDecimal.TEN));
        assertFalse(cash.pay("O1", BigDecimal.TEN, BigDecimal.ONE));
        for (String id : new String[]{null, " "}) {
            assertThrows(IllegalArgumentException.class, () -> cash.pay(id, BigDecimal.TEN, BigDecimal.TEN));
        }
        for (BigDecimal amount : new BigDecimal[]{null, BigDecimal.ONE.negate()}) {
            assertThrows(IllegalArgumentException.class, () -> cash.pay("O1", amount, BigDecimal.TEN));
            assertThrows(IllegalArgumentException.class, () -> cash.pay("O1", BigDecimal.TEN, amount));
        }
        assertThrows(IllegalArgumentException.class, () -> cash.pay("O1", BigDecimal.ONE, new BigDecimal("1.001")));
    }
}
