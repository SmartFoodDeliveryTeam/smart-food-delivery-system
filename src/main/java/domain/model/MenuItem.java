package domain.model;
import java.math.BigDecimal;
public class MenuItem {
    private final String id;
    private final String name;
    private final BigDecimal price;
    private final boolean available;

    public MenuItem(String name, BigDecimal price, boolean available) {
        this(name, name, price, available);
    }

    public MenuItem(String id, String name, BigDecimal price, boolean available) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Item ID is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item name is required");
        }
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("Price cannot be negative or missing");
        }
        this.id = id;
        this.name = name;
        this.price = price;
        this.available = available;
    }
    public String getId() {
        return id;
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
