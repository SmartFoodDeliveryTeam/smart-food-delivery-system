package infrastructure.persistence;

import domain.model.MenuItem;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FileMenuItemIdTest {
    @TempDir Path directory;

    private FileRestaurantRepository repository(String menu) throws Exception {
        Path restaurants = directory.resolve("restaurants.txt");
        Path items = directory.resolve("menu-items.txt");
        Files.writeString(restaurants, "R1|Kitchen|true\nR3|Other|true\n");
        Files.writeString(items, menu);
        return new FileRestaurantRepository(restaurants, items);
    }

    @Test
    void readsExplicitIdsAndLegacyNamesAsIds() throws Exception {
        var restaurant = repository("R1|M1|Meal|18.00|true\nR1|Salad|10.50|true\n")
                .findById("R1").orElseThrow();
        assertEquals("M1", restaurant.getMenu().get(0).getId());
        assertEquals("Meal", restaurant.getMenu().get(0).getName());
        assertEquals("Salad", restaurant.getMenu().get(1).getId());
    }

    @Test
    void duplicateIdsWithinOneRestaurantAreRejected() throws Exception {
        var repository = repository("R1|M1|Meal|18.00|true\nR1|M1|Other meal|22.00|true\n");
        assertThrows(IllegalStateException.class, repository::findAll);
    }

    @Test
    void missingIdsAreRejectedAndSeparateRestaurantsCanReuseIds() throws Exception {
        for (String id : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> new MenuItem(id, "Meal", BigDecimal.TEN, true));
        }
        assertEquals(2, repository("R1|M1|Meal|18.00|true\nR3|M1|Other meal|22.00|true\n").findAll().size());
    }
}
