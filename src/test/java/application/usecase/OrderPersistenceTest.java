package application.usecase;

import domain.model.OrderStatus;
import domain.model.Role;
import domain.model.User;
import infrastructure.persistence.FileDeliveryPolicy;
import infrastructure.persistence.FileOrderRepository;
import infrastructure.persistence.FileRestaurantRepository;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class OrderPersistenceTest {
    @TempDir Path directory;

    @Test
    void fullFlowPreservesSnapshotsAndRejectedActionsAcrossRestart() throws Exception {
        Path restaurants = directory.resolve("restaurants.txt");
        Path menu = directory.resolve("menu-items.txt");
        Path policy = directory.resolve("delivery-policy.txt");
        Path orders = directory.resolve("orders.txt");
        Files.writeString(restaurants, "R1|Kitchen|true\nR3|Other|true\n");
        Files.writeString(menu, "R1|M1|Meal|18.00|true\nR1|M2|Salad|10.50|true\nR1|M3|Soup|8.00|false\nR3|M5|Burger|22.00|true\n");
        Files.writeString(policy, "deliveryZone=Nablus\nrestaurantIds=R1\nminimumOrderValue=20.00\n");
        var customer = new User("customer", "password", Role.CUSTOMER);
        var manager = new User("manager", "password", Role.MANAGER);
        var restaurantRepository = new FileRestaurantRepository(restaurants, menu);
        var service = new OrderService(restaurantRepository, new FileOrderRepository(orders), FileDeliveryPolicy.load(policy));
        String id = service.placeOrder(customer, "R1", Map.of("M1", 2, "M2", 1), "Nablus;Street;12").getId();
        String before = Files.readString(orders);
        for (String invalidId : new String[]{"M3", "M5", "missing"}) {
            Map<String, Integer> basket = new LinkedHashMap<>();
            basket.put("M1", 2);
            basket.put(invalidId, 1);
            assertThrows(IllegalArgumentException.class,
                    () -> service.placeOrder(customer, "R1", basket, "Nablus;Street;12"));
            assertEquals(before, Files.readString(orders));
        }
        Files.writeString(menu, "R1|M1|Renamed|99.00|true\n");
        var restarted = new OrderService(restaurantRepository, new FileOrderRepository(orders), FileDeliveryPolicy.load(policy));
        var loaded = restarted.getOrder(customer, id);
        assertEquals(new BigDecimal("46.50"), loaded.getTotal());
        assertTrue(loaded.getItems().stream().anyMatch(item -> item.name().equals("Meal")));
        restarted.confirmOrder(manager, id);
        restarted.startPreparation(manager, id);
        String preparing = Files.readString(orders);
        assertThrows(IllegalArgumentException.class, () -> restarted.cancelOrder(customer, id));
        assertEquals(preparing, Files.readString(orders));
        assertEquals(OrderStatus.PREPARING, new FileOrderRepository(orders).findById(id).orElseThrow().getStatus());
    }
}
