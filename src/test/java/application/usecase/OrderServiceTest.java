package application.usecase;
import application.port.OrderRepository;
import application.port.RestaurantRepository;
import domain.model.*;
import domain.policy.DeliveryPolicy;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock RestaurantRepository restaurants;
    @Mock OrderRepository orders;
    OrderService service;
    final User customer = new User("customer", "password", Role.CUSTOMER);
    final User manager = new User("manager", "password", Role.MANAGER);
    final String address = "Nablus;Main Street;12";

    @BeforeEach
    void setUp() {
        service = new OrderService(restaurants, orders,
                new DeliveryPolicy("Nablus", Set.of("R1"), new BigDecimal("20.00")));
    }

    private Restaurant restaurant(String id, boolean open) {
        return new Restaurant(id, "Kitchen", open, List.of(
                new MenuItem("M1", "Meal", new BigDecimal("18.00"), true),
                new MenuItem("M2", "Salad", new BigDecimal("10.50"), true),
                new MenuItem("M3", "Soup", new BigDecimal("8.00"), false)));
    }

    private void availableRestaurant() {
        when(restaurants.findById("R1")).thenReturn(Optional.of(restaurant("R1", true)));
    }

    private Order existing(OrderStatus status) {
        return new Order("O1", "customer", "R1", address,
                List.of(new OrderItem("M1", "Meal", new BigDecimal("18.00"), 2)), status);
    }

    @Test
    void createsPendingOrderFromTrustedPricesAndSavesOnce() {
        availableRestaurant();
        Order order = service.placeOrder(customer, "R1", Map.of("M1", 2, "M2", 3), address);
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(new BigDecimal("67.50"), order.getTotal());
        assertEquals("customer", order.getCustomerUsername());
        assertEquals("R1", order.getRestaurantId());
        assertEquals(address, order.getDeliveryAddress());
        assertDoesNotThrow(() -> java.util.UUID.fromString(order.getId()));
        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orders).save(saved.capture());
        assertSame(order, saved.getValue());
        verifyNoMoreInteractions(orders);
    }

    @Test
    void idsAreDistinctAndSnapshotsSurviveMenuPriceChange() {
        availableRestaurant();
        Order first = service.placeOrder(customer, "R1", Map.of("M1", 2), address);
        when(restaurants.findById("R1")).thenReturn(Optional.of(new Restaurant("R1", "Kitchen", true,
                List.of(new MenuItem("M1", "Renamed meal", new BigDecimal("30.00"), true)))));
        Order second = service.placeOrder(customer, "R1", Map.of("M1", 2), address);
        assertNotEquals(first.getId(), second.getId());
        assertEquals(new BigDecimal("36.00"), first.getTotal());
        assertEquals("Meal", first.getItems().get(0).name());
        assertEquals(new BigDecimal("60.00"), second.getTotal());
    }

    @Test
    void acceptsExactMinimumAndRejectsBelowIt() {
        when(restaurants.findById("R1")).thenReturn(Optional.of(new Restaurant("R1", "Kitchen", true,
                List.of(new MenuItem("M1", "Meal", new BigDecimal("10.00"), true)))));
        assertEquals(new BigDecimal("20.00"),
                service.placeOrder(customer, "R1", Map.of("M1", 2), address).getTotal());
        clearInvocations(orders);
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, "R1", Map.of("M1", 1), address));
        verifyNoInteractions(orders);
    }

    @Test
    void rejectsNullOrEmptyBasketBeforeReadingOrSaving() {
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(customer, "R1", null, address));
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(customer, "R1", Map.of(), address));
        verifyNoInteractions(restaurants, orders);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsInvalidQuantityWithoutSaving(Integer quantity) {
        availableRestaurant();
        Map<String, Integer> basket = new LinkedHashMap<>();
        basket.put("M2", 3);
        basket.put("M1", quantity);
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(customer, "R1", basket, address));
        verifyNoInteractions(orders);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "M3", "missing", "M5"})
    void rejectsMissingUnavailableUnknownOrForeignItemWithoutPartialSave(String id) {
        availableRestaurant();
        Map<String, Integer> basket = new LinkedHashMap<>();
        basket.put("M1", 2);
        basket.put(id, 1);
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(customer, "R1", basket, address));
        verifyNoInteractions(orders);
    }

    @Test
    void rejectsAmbiguousItemIds() {
        MenuItem item = new MenuItem("M1", "Meal", BigDecimal.TEN, true);
        when(restaurants.findById("R1")).thenReturn(Optional.of(
                new Restaurant("R1", "Kitchen", true, List.of(item, item))));
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, "R1", Map.of("M1", 3), address));
        verifyNoInteractions(orders);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void rejectsMissingRestaurant(String id) {
        assertThrows(IllegalArgumentException.class, () -> service.placeOrder(customer, id, Map.of("M1", 2), address));
        verifyNoInteractions(restaurants, orders);
    }

    @Test
    void rejectsUnknownAndClosedRestaurant() {
        when(restaurants.findById("missing")).thenReturn(Optional.empty());
        when(restaurants.findById("R1")).thenReturn(Optional.of(restaurant("R1", false)));
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, "missing", Map.of("M1", 2), address));
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, "R1", Map.of("M1", 2), address));
        verifyNoInteractions(orders);
    }

    @Test
    void rejectsOpenRestaurantOutsideZone() {
        when(restaurants.findById("R4")).thenReturn(Optional.of(restaurant("R4", true)));
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, "R4", Map.of("M1", 2), address));
        verifyNoInteractions(orders);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "Nablus", "Nablus;Street;", "Nablus;;1", "Jenin;Street;1"})
    void rejectsMissingInvalidOrOutsideAddress(String invalidAddress) {
        availableRestaurant();
        assertThrows(IllegalArgumentException.class,
                () -> service.placeOrder(customer, "R1", Map.of("M1", 2), invalidAddress));
        verifyNoInteractions(orders);
    }

    @Test
    void requiresCustomerForPlacementAndCancellation() {
        for (User user : new User[]{null, manager}) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.placeOrder(user, "R1", Map.of("M1", 2), address));
            assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(user, "O1"));
        }
        verifyNoInteractions(restaurants, orders);
    }

    @Test
    void cancellationSavesCancelledCopyAndKeepsAllOtherData() {
        Order pending = existing(OrderStatus.PENDING);
        when(orders.findById("O1")).thenReturn(Optional.of(pending));
        Order cancelled = service.cancelOrder(customer, "O1");
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(OrderStatus.PENDING, pending.getStatus());
        assertEquals(pending.getId(), cancelled.getId());
        assertEquals(pending.getCustomerUsername(), cancelled.getCustomerUsername());
        assertEquals(pending.getRestaurantId(), cancelled.getRestaurantId());
        assertEquals(pending.getDeliveryAddress(), cancelled.getDeliveryAddress());
        assertEquals(pending.getItems(), cancelled.getItems());
        assertEquals(pending.getTotal(), cancelled.getTotal());
        verify(orders).save(cancelled);
    }

    @Test
    void rejectedCancellationsNeverSaveOrMutate() {
        for (OrderStatus status : List.of(OrderStatus.PREPARING, OrderStatus.CANCELLED)) {
            Order order = existing(status);
            when(orders.findById("O1")).thenReturn(Optional.of(order));
            BigDecimal total = order.getTotal();
            assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(customer, "O1"));
            assertEquals(status, order.getStatus());
            assertEquals(total, order.getTotal());
            assertEquals(address, order.getDeliveryAddress());
        }
        verify(orders, never()).save(any());
    }

    @Test
    void unknownOrderAndForeignOrderCannotBeViewedOrCancelled() {
        when(orders.findById("missing")).thenReturn(Optional.empty());
        when(orders.findById("O1")).thenReturn(Optional.of(existing(OrderStatus.PENDING)));
        User other = new User("other", "password", Role.CUSTOMER);
        assertThrows(IllegalArgumentException.class, () -> service.getOrder(customer, "missing"));
        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(customer, "missing"));
        assertThrows(IllegalArgumentException.class, () -> service.getOrder(other, "O1"));
        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(other, "O1"));
        verify(orders, never()).save(any());
    }

    @Test
    void missingLoginAndOrderIdAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.getOrder(null, "O1"));
        for (String id : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> service.getOrder(customer, id));
        }
        verifyNoInteractions(orders);
    }

    @Test
    void managerCanViewAndStartPreparationButCustomerCannot() {
        Order pending = existing(OrderStatus.PENDING);
        when(orders.findById("O1")).thenReturn(Optional.of(pending));
        assertSame(pending, service.getOrder(manager, "O1"));
        for (User user : new User[]{null, customer}) {
            assertThrows(IllegalArgumentException.class, () -> service.startPreparation(user, "O1"));
        }
        when(orders.findById("O1")).thenReturn(Optional.of(pending.confirm()));
        Order preparing = service.startPreparation(manager, "O1");
        assertEquals(OrderStatus.PREPARING, preparing.getStatus());
        assertEquals(OrderStatus.PENDING, pending.getStatus());
        assertEquals(pending.getItems(), preparing.getItems());
        verify(orders).save(preparing);
    }

    @Test
    void cannotRestartPreparationOnTerminalOrPreparingOrder() {
        for (OrderStatus status : List.of(OrderStatus.PREPARING, OrderStatus.CANCELLED)) {
            when(orders.findById("O1")).thenReturn(Optional.of(existing(status)));
            assertThrows(IllegalArgumentException.class, () -> service.startPreparation(manager, "O1"));
        }
        verify(orders, never()).save(any());
    }
}
