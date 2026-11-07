package infrastructure.persistence;

import domain.model.Order;
import domain.model.OrderItem;
import domain.model.OrderStatus;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class FileOrderRepositoryTest {
    @TempDir Path directory;

    private Order order(String id) {
        return new Order(id, "customer", "R1", "Nablus;شارع الجامعة|East;12",
                List.of(new OrderItem("M1", "وجبة | meal", new BigDecimal("18.00"), 2),
                        new OrderItem("M2", "Salad", new BigDecimal("10.50"), 1)), OrderStatus.PENDING);
    }

    @Test
    void missingFileIsEmptyAndFirstSaveCreatesIt() {
        Path file = directory.resolve("new/data/orders.txt");
        FileOrderRepository repository = new FileOrderRepository(file);
        assertTrue(repository.findById("missing").isEmpty());
        repository.save(order("O1"));
        Order loaded = new FileOrderRepository(file).findById("O1").orElseThrow();
        assertEquals("O1", loaded.getId());
        assertEquals("customer", loaded.getCustomerUsername());
        assertEquals("R1", loaded.getRestaurantId());
        assertEquals(order("O1").getDeliveryAddress(), loaded.getDeliveryAddress());
        assertEquals(order("O1").getItems(), loaded.getItems());
        assertEquals(new BigDecimal("46.50"), loaded.getTotal());
        assertEquals(OrderStatus.PENDING, loaded.getStatus());
    }

    @Test
    void savesMultipleOrdersAndUpdatesOnlySelectedOrderAcrossInstances() throws Exception {
        Path file = directory.resolve("orders.txt");
        FileOrderRepository repository = new FileOrderRepository(file);
        repository.save(order("O1"));
        repository.save(order("O2"));
        repository.save(order("O1").cancel());
        FileOrderRepository restarted = new FileOrderRepository(file);
        assertEquals(OrderStatus.CANCELLED, restarted.findById("O1").orElseThrow().getStatus());
        assertEquals(OrderStatus.PENDING, restarted.findById("O2").orElseThrow().getStatus());
        assertEquals(2, Files.readAllLines(file).size());
        assertTrue(restarted.findById("missing").isEmpty());
        try (var files = Files.list(directory)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    void preparingStatusPersistsAndRejectedCancellationLeavesExactFileIntact() throws Exception {
        Path file = directory.resolve("orders.txt");
        FileOrderRepository repository = new FileOrderRepository(file);
        repository.save(order("O1").confirm().startPreparation());
        String before = Files.readString(file);
        Order preparing = new FileOrderRepository(file).findById("O1").orElseThrow();
        assertThrows(IllegalArgumentException.class, preparing::cancel);
        assertEquals(OrderStatus.PREPARING, preparing.getStatus());
        assertEquals(before, Files.readString(file));
    }

    @Test
    void ignoresBlankLinesAndRejectsNullSave() throws Exception {
        Path file = directory.resolve("orders.txt");
        Files.writeString(file, "\n  \n");
        FileOrderRepository repository = new FileOrderRepository(file);
        assertTrue(repository.findById("O1").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> repository.save(null));
        repository.save(order("O1"));
        assertTrue(repository.findById("O1").isPresent());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "broken", "TzE=|Yw==|UjE=|YQ==|PENDING",
            "TzE=|Yw==|UjE=|YQ==|PENDING|TTE=|TWVhbA==|18.00|1|extra",
            "TzE=|Yw==|UjE=|YQ==|UNKNOWN|TTE=|TWVhbA==|18.00|1",
            "!|Yw==|UjE=|YQ==|PENDING|TTE=|TWVhbA==|18.00|1",
            "TzE=|Yw==|UjE=|YQ==|PENDING|TTE=|TWVhbA==|bad|1",
            "TzE=|Yw==|UjE=|YQ==|PENDING|TTE=|TWVhbA==|18.00|bad",
            "TzE=|Yw==|UjE=|YQ==|PENDING|TTE=|TWVhbA==|18.00|0",
            "TzE=|Yw==|UjE=|YQ==|PENDING|TTE=|TWVhbA==|-1|1"
    })
    void corruptedDataIsReportedAndNeverOverwritten(String line) throws Exception {
        Path file = directory.resolve("orders.txt");
        Files.writeString(file, line);
        FileOrderRepository repository = new FileOrderRepository(file);
        assertThrows(IllegalStateException.class, () -> repository.findById("O1"));
        assertThrows(IllegalStateException.class, () -> repository.save(order("O2")));
        assertEquals(line, Files.readString(file));
    }

    @Test
    void rejectsDuplicateOrderIdsWithoutLosingFile() throws Exception {
        Path file = directory.resolve("orders.txt");
        FileOrderRepository repository = new FileOrderRepository(file);
        repository.save(order("O1"));
        String row = Files.readString(file);
        Files.writeString(file, row + row);
        assertThrows(IllegalStateException.class, () -> repository.findById("O1"));
        assertEquals(row + row, Files.readString(file));
    }

    @Test
    void unreadableOrUnwritablePathsHaveClearErrors() throws Exception {
        IllegalStateException read = assertThrows(IllegalStateException.class,
                () -> new FileOrderRepository(directory).findById("O1"));
        assertTrue(read.getMessage().contains("Cannot read orders file"));
        Path regularFile = directory.resolve("not-a-directory");
        Files.writeString(regularFile, "keep");
        IllegalStateException write = assertThrows(IllegalStateException.class,
                () -> new FileOrderRepository(regularFile.resolve("orders.txt")).save(order("O1")));
        assertTrue(write.getMessage().contains("orders file"));
        assertEquals("keep", Files.readString(regularFile));
    }
}
