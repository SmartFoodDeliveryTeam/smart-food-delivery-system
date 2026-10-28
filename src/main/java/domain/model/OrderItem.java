package domain.model;

import java.math.BigDecimal;

public record OrderItem(String itemId, String name, BigDecimal unitPrice, int quantity) {
    public OrderItem {
        if (itemId == null || itemId.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item ID and name are required");
        }
        if (unitPrice == null || unitPrice.signum() < 0) {
            throw new IllegalArgumentException("Item price cannot be negative or missing");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be a positive whole number");
        }
    }

    public BigDecimal subtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
