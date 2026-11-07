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

class FileDriverRepositoryTest {
    @TempDir Path directory;

    private Order assigned(String id) {
        return new Order(id, "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, 2)), OrderStatus.PENDING, "D1");
    }

    @Test
    void loadsUtf8DriversAndDerivesBusyAfterRestartWithoutEditingCatalog() throws Exception {
        Path file = directory.resolve("drivers.txt");
        String data = "\nD1|أحمد|AVAILABLE|R1|1.20|8\nD2|Omar|BUSY|R1|0.5|1\n  \n";
        Files.writeString(file, data);
        FileOrderRepository orders = new FileOrderRepository(directory.resolve("orders.txt"));
        FileDriverRepository drivers = new FileDriverRepository(file, orders);
        assertEquals(DriverStatus.AVAILABLE, drivers.findAll().get(0).status());
        assertEquals("أحمد", drivers.findAll().get(0).name());
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(1).status());
        orders.save(assigned("O1"));
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(0).status());
        FileDriverRepository restarted = new FileDriverRepository(file,
                new FileOrderRepository(directory.resolve("orders.txt")));
        assertEquals(DriverStatus.BUSY, restarted.findAll().get(0).status());
        assertEquals(data, Files.readString(file));
        assertThrows(UnsupportedOperationException.class, () -> drivers.findAll().clear());
    }

    @Test
    void cancellationOrDeliveryReleasesDriverAndRetainsAuditReference() throws Exception {
        Path file = directory.resolve("drivers.txt");
        Files.writeString(file, "D1|Ahmad|AVAILABLE|R1|1.20|8\n");
        FileOrderRepository orders = new FileOrderRepository(directory.resolve("orders.txt"));
        FileDriverRepository drivers = new FileDriverRepository(file, orders);
        orders.save(assigned("O1").cancel());
        assertEquals(DriverStatus.AVAILABLE, drivers.findAll().get(0).status());
        orders.save(assigned("O2").confirm().startPreparation().markReady().sendOutForDelivery());
        assertEquals(DriverStatus.BUSY, drivers.findAll().get(0).status());
        orders.save(orders.findById("O2").orElseThrow().markDelivered());
        assertEquals(DriverStatus.AVAILABLE, drivers.findAll().get(0).status());
        assertEquals("D1", orders.findById("O2").orElseThrow().getDriverId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"broken", "D1|Ahmad|UNKNOWN|R1|1.2|8", "D1|Ahmad|AVAILABLE|R1|bad|8",
            "D1|Ahmad|AVAILABLE|R1|1.2|bad", "D1|Ahmad|AVAILABLE|R1|-1|8",
            "D1|Ahmad|AVAILABLE|R1|1.2|-1", "|Ahmad|AVAILABLE|R1|1.2|8",
            "D1|Ahmad|AVAILABLE|R1|1.2|8\nD1|Other|AVAILABLE|R3|2|2"})
    void malformedDriverFilesAreReportedWithoutModification(String data) throws Exception {
        Path file = directory.resolve("drivers.txt");
        Files.writeString(file, data);
        FileDriverRepository drivers = new FileDriverRepository(file,
                new FileOrderRepository(directory.resolve("orders.txt")));
        assertThrows(IllegalStateException.class, drivers::findAll);
        assertEquals(data, Files.readString(file));
    }

    @Test
    void emptyFileHasNoCandidatesAndMissingFileReportsError() throws Exception {
        Path file = directory.resolve("drivers.txt");
        FileDriverRepository drivers = new FileDriverRepository(file,
                new FileOrderRepository(directory.resolve("orders.txt")));
        assertThrows(IllegalStateException.class, drivers::findAll);
        Files.writeString(file, "\n");
        assertTrue(drivers.findAll().isEmpty());
    }

    @Test
    void brokenOrderStoreCannotMakeABusyDriverLookAvailable() throws Exception {
        Files.writeString(directory.resolve("drivers.txt"), "D1|Ahmad|AVAILABLE|R1|1.2|8\n");
        Files.writeString(directory.resolve("orders.txt"), "broken");
        FileDriverRepository drivers = new FileDriverRepository(directory.resolve("drivers.txt"),
                new FileOrderRepository(directory.resolve("orders.txt")));
        assertThrows(IllegalStateException.class, drivers::findAll);
    }
}
