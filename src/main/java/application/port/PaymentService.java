package application.port;

import java.math.BigDecimal;

public interface PaymentService {
    boolean pay(String orderId, BigDecimal amountDue, BigDecimal cashReceived);
}
