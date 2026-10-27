package infrastructure.persistence;

import domain.model.MenuItem;
import domain.model.Restaurant;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FileRestaurantRepositoryTest {
    @TempDir
    Path directory;
    private Path restaurantsFile;
    private Path menuFile;
    private FileRestaurantRepository restaurants;

    @BeforeEach
    void setUp() throws IOException {
        restaurantsFile = directory.resolve("restaurants.txt");
        menuFile = directory.resolve("menu-items.txt");
        Files.writeString(restaurantsFile, "R1|Kitchen|true\nR2|Closed|false\n");
        Files.writeString(menuFile, "R1|Salad|10.50|true\nR1|Soup|8.00|false\nR2|Pizza|30.00|true\n");
        restaurants = new FileRestaurantRepository(restaurantsFile, menuFile);
    }

    @Test
    void loadsRestaurantStateAndItsOwnMenu() {
        List<Restaurant> result = restaurants.findAll();
        assertEquals(List.of("R1", "R2"), result.stream().map(Restaurant::getId).toList());
        assertTrue(result.get(0).isOpen());
        assertFalse(result.get(1).isOpen());
        MenuItem salad = result.get(0).getMenu().get(0);
        assertEquals("Salad", salad.getName());
        assertEquals(new BigDecimal("10.50"), salad.getPrice());
        assertTrue(salad.isAvailable());
        assertFalse(result.get(0).getMenu().get(1).isAvailable());
        assertEquals(List.of("Pizza"), result.get(1).getMenu().stream().map(MenuItem::getName).toList());
    }

    @Test
    void lookupFindsKnownIdAndRejectsUnknownId() {
        assertEquals("Kitchen", restaurants.findById("R1").orElseThrow().getName());
        assertTrue(restaurants.findById("missing").isEmpty());
    }

    @Test
    void emptyFilesAreAllowed() throws IOException {
        Files.writeString(restaurantsFile, "");
        Files.writeString(menuFile, "");
        assertTrue(restaurants.findAll().isEmpty());
    }

    @Test
    void restaurantMayHaveNoMenuItems() throws IOException {
        Files.writeString(menuFile, "");
        assertTrue(restaurants.findById("R1").orElseThrow().getMenu().isEmpty());
    }

    @Test
    void blankLinesAreIgnoredInBothFiles() throws IOException {
        Files.writeString(restaurantsFile, "\n  \nR1|Kitchen|true\n");
        Files.writeString(menuFile, "\nR1|Salad|10.50|true\n\n");
        assertEquals(1, restaurants.findAll().size());
        assertEquals(1, restaurants.findById("R1").orElseThrow().getMenu().size());
    }

    @Test
    void changesPersistAcrossNewInstances() throws IOException {
        Files.writeString(restaurantsFile, "R1|Renamed Kitchen|false\n");
        Files.writeString(menuFile, "R1|Salad|12.75|false\n");
        FileRestaurantRepository restarted = new FileRestaurantRepository(restaurantsFile, menuFile);
        Restaurant result = restarted.findById("R1").orElseThrow();
        assertEquals("Renamed Kitchen", result.getName());
        assertFalse(result.isOpen());
        assertEquals(new BigDecimal("12.75"), result.getMenu().get(0).getPrice());
        assertFalse(result.getMenu().get(0).isAvailable());
        assertEquals("R1|Renamed Kitchen|false\n", Files.readString(restaurantsFile));
    }

    @Test
    void duplicateRestaurantIdsAreRejected() throws IOException {
        Files.writeString(restaurantsFile, "R1|First|true\nR1|Second|false");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void orphanMenuRowsAreRejected() throws IOException {
        Files.writeString(menuFile, "R9|Salad|10.50|true");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void wrongRestaurantColumnCountIsRejected() throws IOException {
        Files.writeString(restaurantsFile, "R1|Kitchen");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void wrongMenuColumnCountIsRejected() throws IOException {
        Files.writeString(menuFile, "R1|Salad|10.50|true|extra");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void invalidRestaurantBooleanIsRejected() throws IOException {
        Files.writeString(restaurantsFile, "R1|Kitchen|yes\nR2|Closed|false");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void invalidMenuBooleanIsRejected() throws IOException {
        Files.writeString(menuFile, "R1|Salad|10.50|yes");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void invalidMenuPricesAreRejected() throws IOException {
        for (String price : new String[]{"-1.00", "abc", ""}) {
            Files.writeString(menuFile, "R1|Salad|" + price + "|true");
            assertThrows(IllegalStateException.class, restaurants::findAll);
        }
    }

    @Test
    void blankRestaurantIdentityIsRejected() throws IOException {
        Files.writeString(restaurantsFile, "R1||true\nR2|Closed|false");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void blankMenuNameIsRejected() throws IOException {
        Files.writeString(menuFile, "R1||10.50|true");
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }

    @Test
    void missingRestaurantFileIsReported() throws IOException {
        Files.delete(restaurantsFile);
        assertTrue(assertThrows(IllegalStateException.class, restaurants::findAll)
                .getMessage().startsWith("Cannot read restaurant or menu file"));
    }

    @Test
    void missingMenuFileIsReported() throws IOException {
        Files.delete(menuFile);
        assertThrows(IllegalStateException.class, restaurants::findAll);
    }
}
