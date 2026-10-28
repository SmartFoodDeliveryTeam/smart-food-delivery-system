package infrastructure.persistence;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FileDeliveryPolicyTest {
    @TempDir Path directory;

    @Test
    void loadsEditableUtf8PolicyAndRejectsOtherRestaurants() throws Exception {
        Path file = directory.resolve("delivery-policy.txt");
        Files.writeString(file, "deliveryZone=نابلس\nrestaurantIds=R1, R3\nminimumOrderValue=25.50\n");
        var policy = FileDeliveryPolicy.load(file);
        assertDoesNotThrow(() -> policy.validate("R3", "نابلس;الجامعة;12", new BigDecimal("25.50")));
        assertThrows(IllegalArgumentException.class,
                () -> policy.validate("R4", "نابلس;الجامعة;12", new BigDecimal("25.50")));
        assertThrows(IllegalArgumentException.class,
                () -> policy.validate("R1", "نابلس;الجامعة;12", new BigDecimal("25.49")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "deliveryZone=Nablus", "deliveryZone=Nablus\nminimumOrderValue=20",
            "restaurantIds=R1\nminimumOrderValue=20",
            "deliveryZone=Nablus\nrestaurantIds=R1\nminimumOrderValue=-1",
            "deliveryZone=Nablus\nrestaurantIds=R1\nminimumOrderValue=bad"})
    void reportsInvalidConfiguration(String text) throws Exception {
        Path file = directory.resolve("delivery-policy.txt");
        Files.writeString(file, text);
        assertThrows(IllegalStateException.class, () -> FileDeliveryPolicy.load(file));
    }

    @Test
    void reportsMissingConfiguration() {
        assertThrows(IllegalStateException.class,
                () -> FileDeliveryPolicy.load(directory.resolve("missing.txt")));
    }
}
