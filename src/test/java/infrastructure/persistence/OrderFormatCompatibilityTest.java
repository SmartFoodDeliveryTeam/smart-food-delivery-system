package infrastructure.persistence;

import domain.model.*;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class OrderFormatCompatibilityTest {
    @TempDir Path directory;

    @Test
    void actualVersionTwoAndThreeRowsRemainReadable() throws Exception {
        Path file = directory.resolve("orders.txt");
        String identity = "TzE=|Y3VzdG9tZXI=|UjE=|TmFibHVzO1N0cmVldDsx|PENDING|RDE=";
        String items = "TTE=|TWVhbA==|18.00|2";
        Files.writeString(file, "v2|" + identity + "|" + items);
        Order v2 = new FileOrderRepository(file).findById("O1").orElseThrow();
        assertEquals("D1", v2.getDriverId());
        assertEquals("STANDARD", v2.getType().name());
        assertNull(v2.getBill());
        Files.writeString(file, "v3|" + identity + "|36.00|4.00|0.00|Tk9STUFM|PAID|2|-|" + items);
        Order v3 = new FileOrderRepository(file).findById("O1").orElseThrow();
        assertEquals(PaymentStatus.PAID, v3.getPaymentStatus());
        assertEquals(new BigDecimal("40.00"), v3.getBill().total());
        assertEquals(new BigDecimal("2"), v3.getDistanceKm());
        assertEquals("STANDARD", v3.getType().name());
    }

    @Test
    void invalidScheduledTimeInVersionFourIsReportedWithoutOverwriting() throws Exception {
        Path file = directory.resolve("orders.txt");
        String prefix = "v4|TzE=|Y3VzdG9tZXI=|UjE=|TmFibHVzO1N0cmVldDsx|PENDING||||||UNPAID|2|";
        for (String type : new String[]{"SCHEDULED|invalid", "STANDARD|2027-01-01T00:00:00Z", "UNKNOWN|"}) {
            String row = prefix + type + "|TTE=|TWVhbA==|18.00|2";
            Files.writeString(file, row);
            assertThrows(IllegalStateException.class, () -> new FileOrderRepository(file).findAll());
            assertEquals(row, Files.readString(file));
        }
    }

    @Test
    void legacyOrdersMigrateOnSaveWithoutChangingSnapshotsOrIds() throws Exception {
        Path file = directory.resolve("orders.txt");
        String legacy = "TzE=|Y3VzdG9tZXI=|UjE=|TmFibHVzO1N0cmVldDsx|PENDING|TTE=|TWVhbA==|18.00|2\n";
        Files.writeString(file, legacy);
        FileOrderRepository orders = new FileOrderRepository(file);
        Order original = orders.findById("O1").orElseThrow();
        assertNull(original.getDriverId());
        assertEquals(new BigDecimal("36.00"), original.getTotal());
        assertEquals(legacy, Files.readString(file));
        orders.save(original.assignDriver("D1"));
        assertTrue(Files.readString(file).startsWith("v4|"));
        Order reloaded = new FileOrderRepository(file).findById("O1").orElseThrow();
        assertEquals("D1", reloaded.getDriverId());
        assertEquals(original.getItems(), reloaded.getItems());
        assertEquals(original.getDeliveryAddress(), reloaded.getDeliveryAddress());
        assertEquals(original.getTotal(), reloaded.getTotal());
        assertEquals("O1", reloaded.getId());
    }

    @Test
    void versionTwoSupportsBothAssignedAndUnassignedOrders() {
        FileOrderRepository orders = new FileOrderRepository(directory.resolve("orders.txt"));
        Order pending = new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, 2)), OrderStatus.PENDING);
        orders.save(pending);
        orders.save(new Order("O2", "customer", "R1", "Nablus;Street;1", pending.getItems(), OrderStatus.PENDING, "D2"));
        List<Order> loaded = orders.findAll();
        assertEquals(2, loaded.size());
        assertNull(orders.findById("O1").orElseThrow().getDriverId());
        assertEquals("D2", orders.findById("O2").orElseThrow().getDriverId());
        assertThrows(UnsupportedOperationException.class, loaded::clear);
    }

    @ParameterizedTest
    @ValueSource(strings = {"v2|bad", "v2|TzE=|Yw==|UjE=|YQ==|PENDING||TTE=|TWVhbA==|18|2|extra",
            "v2|TzE=|Yw==|UjE=|YQ==|OUT_FOR_DELIVERY||TTE=|TWVhbA==|18|2",
            "v2|TzE=|Yw==|UjE=|YQ==|PENDING|!|TTE=|TWVhbA==|18|2"})
    void invalidVersionTwoRowsArePreservedAndRejected(String text) throws Exception {
        Path file = directory.resolve("orders.txt");
        Files.writeString(file, text);
        FileOrderRepository orders = new FileOrderRepository(file);
        assertThrows(IllegalStateException.class, orders::findAll);
        assertEquals(text, Files.readString(file));
    }
}
