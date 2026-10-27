package domain.model;
import java.math.BigDecimal;
public class MenuItem {
    private final String name;
    private final BigDecimal price;
    private final boolean available;

    public MenuItem(String name, BigDecimal price, boolean available) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item name is required");
        }
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("Price cannot be negative or missing");
        }
        this.name = name;
        this.price = price;
        this.available = available;
    }
    public String getName() {
        return name;
    }
    public BigDecimal getPrice() {
        return price;
    }
    public boolean isAvailable() {
        return available;
    }
}
