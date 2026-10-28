package domain.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderTest {
    private final OrderItem item = new OrderItem("M1", "Meal", new BigDecimal("0.10"), 3);

    private Order order(String id, String customer, String restaurant, String address, List<OrderItem> items) {
        return new Order(id, customer, restaurant, address, items, OrderStatus.PENDING);
    }

    @Test
    void totalsAreExactAndOrderItemsCannotBeChanged() {
        List<OrderItem> items = new ArrayList<>(List.of(item));
        Order order = order("O1", "customer", "R1", "Nablus;Street;1", items);
        items.clear();
        assertEquals(new BigDecimal("0.30"), order.getTotal());
        assertThrows(UnsupportedOperationException.class, () -> order.getItems().clear());
        assertEquals(new BigDecimal("0.30"), item.subtotal());
        assertEquals("M1", item.itemId());
        assertEquals("Meal", item.name());
        assertEquals(3, item.quantity());
    }

    @Test
    void requiredOrderFieldsCannotBeMissing() {
        for (String value : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> order(value, "customer", "R1", "address", List.of(item)));
            assertThrows(IllegalArgumentException.class, () -> order("O1", value, "R1", "address", List.of(item)));
            assertThrows(IllegalArgumentException.class, () -> order("O1", "customer", value, "address", List.of(item)));
            assertThrows(IllegalArgumentException.class, () -> order("O1", "customer", "R1", value, List.of(item)));
        }
        assertThrows(IllegalArgumentException.class, () -> order("O1", "customer", "R1", "address", null));
        assertThrows(IllegalArgumentException.class, () -> order("O1", "customer", "R1", "address", List.of()));
        assertThrows(IllegalArgumentException.class, () -> order("O1", "customer", "R1", "address", Arrays.asList(item, null)));
        assertThrows(NullPointerException.class,
                () -> new Order("O1", "customer", "R1", "address", List.of(item), null));
    }

    @Test
    void validatesSnapshotFieldsPriceAndQuantity() {
        for (String value : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> new OrderItem(value, "Meal", BigDecimal.TEN, 1));
            assertThrows(IllegalArgumentException.class, () -> new OrderItem("M1", value, BigDecimal.TEN, 1));
        }
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("M1", "Meal", null, 1));
        assertThrows(IllegalArgumentException.class, () -> new OrderItem("M1", "Meal", BigDecimal.ONE.negate(), 1));
        for (int quantity : new int[]{0, -1}) {
            assertThrows(IllegalArgumentException.class, () -> new OrderItem("M1", "Meal", BigDecimal.TEN, quantity));
        }
        assertEquals(BigDecimal.ZERO, new OrderItem("M1", "Free", BigDecimal.ZERO, 1).subtotal());
    }
}
