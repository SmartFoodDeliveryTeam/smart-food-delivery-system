package application.usecase;

import application.port.RestaurantRepository;
import domain.model.MenuItem;
import domain.model.Restaurant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {
    @Mock
    private RestaurantRepository restaurants;
    private CatalogService catalog;
    private Restaurant open;

    @BeforeEach
    void setUp() {
        catalog = new CatalogService(restaurants);
        open = new Restaurant("R1", "Kitchen", true, List.of(
                new MenuItem("Shawarma", new BigDecimal("18.00"), true),
                new MenuItem("Soup", new BigDecimal("8.00"), false),
                new MenuItem("Salad", new BigDecimal("10.50"), true)));
    }

    @Test
    void onlyOpenRestaurantsAreDisplayed() {
        Restaurant closed = new Restaurant("R2", "Closed", false, List.of());
        when(restaurants.findAll()).thenReturn(List.of(open, closed));
        assertEquals(List.of(open), catalog.getOpenRestaurants());
        verify(restaurants).findAll();
    }

    @Test
    void noRestaurantsReturnsEmptyList() {
        when(restaurants.findAll()).thenReturn(List.of());
        assertTrue(catalog.getOpenRestaurants().isEmpty());
        verify(restaurants).findAll();
    }

    @Test
    void allClosedRestaurantsReturnsEmptyList() {
        when(restaurants.findAll()).thenReturn(List.of(new Restaurant("R2", "Closed", false, List.of())));
        assertTrue(catalog.getOpenRestaurants().isEmpty());
    }

    @Test
    void onlyAvailableMenuItemsAreDisplayed() {
        when(restaurants.findById("R1")).thenReturn(Optional.of(open));
        assertEquals(List.of("Shawarma", "Salad"),
                catalog.getAvailableMenu("R1").stream().map(MenuItem::getName).toList());
        verify(restaurants).findById("R1");
    }

    @Test
    void pricesStayCorrect() {
        when(restaurants.findById("R1")).thenReturn(Optional.of(open));
        List<MenuItem> menu = catalog.getAvailableMenu("R1");
        assertEquals(new BigDecimal("18.00"), menu.get(0).getPrice());
        assertEquals(new BigDecimal("10.50"), menu.get(1).getPrice());
    }

    @Test
    void unknownRestaurantIsRejected() {
        when(restaurants.findById("unknown")).thenReturn(Optional.empty());
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> catalog.getAvailableMenu("unknown"));
        assertEquals("Restaurant not found", error.getMessage());
        verify(restaurants).findById("unknown");
    }

    @Test
    void closedRestaurantMenuIsRejected() {
        when(restaurants.findById("R2")).thenReturn(Optional.of(new Restaurant("R2", "Closed", false, List.of())));
        assertEquals("Restaurant is closed", assertThrows(IllegalArgumentException.class,
                () -> catalog.getAvailableMenu("R2")).getMessage());
    }

    @Test
    void emptyMenuReturnsEmptyList() {
        when(restaurants.findById("R3")).thenReturn(Optional.of(new Restaurant("R3", "Empty", true, List.of())));
        assertTrue(catalog.getAvailableMenu("R3").isEmpty());
    }

    @Test
    void unavailableMenuReturnsEmptyList() {
        Restaurant soldOut = new Restaurant("R4", "Sold out", true, List.of(
                new MenuItem("Pizza", new BigDecimal("30.00"), false)));
        when(restaurants.findById("R4")).thenReturn(Optional.of(soldOut));
        assertTrue(catalog.getAvailableMenu("R4").isEmpty());
    }
}
