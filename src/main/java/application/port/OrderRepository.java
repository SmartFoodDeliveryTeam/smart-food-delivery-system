package application.port;

import domain.model.Order;
import java.util.Optional;
import java.util.List;

public interface OrderRepository {
    Optional<Order> findById(String id);
    List<Order> findAll();
    void save(Order order);
}
