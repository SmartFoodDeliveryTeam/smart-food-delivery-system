package infrastructure.payment;

import application.port.PaymentService;
import java.math.BigDecimal;

public class CashPaymentService implements PaymentService {
    @Override
    public boolean pay(String orderId, BigDecimal amountDue, BigDecimal cashReceived) {
        if (orderId == null || orderId.isBlank() || amountDue == null || amountDue.signum() < 0
                || cashReceived == null || cashReceived.signum() < 0 || cashReceived.scale() > 2) {
            throw new IllegalArgumentException("Valid order, amount and cash are required");
        }
        return cashReceived.compareTo(amountDue) >= 0;
    }
}
