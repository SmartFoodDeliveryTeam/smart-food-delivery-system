package domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record ScheduledOrder(Instant scheduledTime) implements OrderType {
    public ScheduledOrder {
        if (scheduledTime == null) {
            throw new IllegalArgumentException("Scheduled delivery time is required");
        }
    }

    public String name() { return "SCHEDULED"; }
    public BigDecimal additionalFee() { return BigDecimal.ZERO; }

    public void validate(Instant now) {
        if (!scheduledTime.isAfter(Objects.requireNonNull(now))) {
            throw new IllegalArgumentException("Scheduled delivery must be in the future");
        }
    }
}
