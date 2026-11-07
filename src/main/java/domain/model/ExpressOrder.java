package domain.model;

import java.math.BigDecimal;
import java.time.Instant;

public record ExpressOrder() implements OrderType {
    public String name() { return "EXPRESS"; }
    public BigDecimal additionalFee() { return new BigDecimal("5.00"); }
    public void validate(Instant now) { }
}
