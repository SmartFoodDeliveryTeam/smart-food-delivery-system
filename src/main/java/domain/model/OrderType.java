package domain.model;

import java.math.BigDecimal;
import java.time.Instant;

public interface OrderType {
    String name();
    BigDecimal additionalFee();
    void validate(Instant now);
    default Instant scheduledTime() { return null; }
}
