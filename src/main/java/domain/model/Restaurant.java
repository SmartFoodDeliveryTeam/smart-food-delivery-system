package domain.model;
import java.util.List;
public class Restaurant {
    private final String id;
    private final String name;
    private final boolean open;
    private final List<MenuItem> menu;
    public Restaurant(String id, String name, boolean open, List<MenuItem> menu) {
        if (id == null || id.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("Restaurant ID and name are required");
        }
        this.id = id;
        this.name = name;
        this.open = open;
        this.menu = List.copyOf(menu);
    }
    public String getId() {
        return id;
    }
    public String getName() {
        return name;
    }
    public boolean isOpen() {
        return open;
    }
    public List<MenuItem> getMenu() {
        return menu;
    }
}
