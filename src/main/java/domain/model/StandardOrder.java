package domain.model;

import java.math.BigDecimal;
import java.time.Instant;

public record StandardOrder() implements OrderType {
    public String name() { return "STANDARD"; }
    public BigDecimal additionalFee() { return BigDecimal.ZERO; }
    public void validate(Instant now) { }
}
