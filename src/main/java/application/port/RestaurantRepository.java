package application.port;

import domain.model.Restaurant;
import java.util.List;
import java.util.Optional;

public interface RestaurantRepository {
    List<Restaurant> findAll();
    Optional<Restaurant> findById(String id);
}
