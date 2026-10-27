package application.usecase;

import application.port.RestaurantRepository;
import domain.model.MenuItem;
import domain.model.Restaurant;
import java.util.List;

public class CatalogService {
    private final RestaurantRepository restaurants;

    public CatalogService(RestaurantRepository restaurants) {
        this.restaurants = restaurants;
    }

    public List<Restaurant> getOpenRestaurants() {
        return restaurants.findAll().stream()
                .filter(Restaurant::isOpen)
                .toList();
    }

    public List<MenuItem> getAvailableMenu(String restaurantId) {
        Restaurant restaurant = restaurants.findById(restaurantId)
                .orElseThrow(() -> new IllegalArgumentException("Restaurant not found"));
        if (!restaurant.isOpen()) {
            throw new IllegalArgumentException("Restaurant is closed");
        }
        return restaurant.getMenu().stream()
                .filter(MenuItem::isAvailable)
                .toList();
    }
}
