package presentation;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

import domain.model.Order;
import domain.model.OrderItem;
import domain.model.OrderStatus;
import infrastructure.persistence.FileOrderRepository;

@ResourceLock("console")
class Sprint3MainTest {
    @TempDir Path directory;

    @BeforeEach
    void setUp() throws Exception {
        Files.writeString(directory.resolve("users.txt"), "customer|customer123|CUSTOMER\nmanager|manager123|MANAGER\n");
        Files.writeString(directory.resolve("restaurants.txt"), "R1|Kitchen|true\n");
        Files.writeString(directory.resolve("menu-items.txt"), "R1|M1|Meal|18.00|true\n");
        Files.writeString(directory.resolve("delivery-policy.txt"), "deliveryZone=Nablus\nrestaurantIds=R1\nminimumOrderValue=20.00\n");
        Files.writeString(directory.resolve("drivers.txt"), "D1|Ahmad|AVAILABLE|R1|1.20|8\nD2|Omar|AVAILABLE|R1|3.00|4\n");
        new FileOrderRepository(directory.resolve("orders.txt")).save(new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", new BigDecimal("18.00"), 2)), OrderStatus.PENDING));
    }

    private String runMain(String input) {
        InputStream savedIn = System.in;
        PrintStream savedOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(capture);
            Main.main(new String[]{directory.toString()});
        } finally {
            System.setIn(savedIn);
            System.setOut(savedOut);
        }
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void managerAssignsNearestAndCompletesDeliveryWithCustomerNotifications() {
        String output = runMain("manager\nmanager123\n7\n8\nO1\n1\n7\n11\nO1\n6\nO1\n12\nO1\n9\nO1\n10\nO1\n7\n0\n");
        assertTrue(output.contains("D1 - Ahmad - AVAILABLE"));
        assertTrue(output.contains("D1 - Ahmad - BUSY"));
        assertTrue(output.contains("Notification to customer: Driver D1 assigned to order O1"));
        assertTrue(output.contains("Notification to customer: Order O1 is out for delivery"));
        assertTrue(output.contains("Notification to customer: Order O1 has been delivered"));
        assertTrue(output.contains("Status: DELIVERED"));
        assertTrue(output.contains("Driver: D1"));
        assertTrue(output.contains("Total: 36.00 NIS"));
        String viewed = runMain("customer\ncustomer123\n4\nO1\n0\n");
        assertTrue(viewed.contains("Status: DELIVERED"));
        assertTrue(viewed.contains("Driver: D1"));
    }

    @Test
    void fastestSelectionDiffersFromNearest() {
        String output = runMain("manager\nmanager123\n8\nO1\n2\n0\n");
        assertTrue(output.contains("Driver: D2"));
        assertTrue(output.contains("Driver D2 assigned to order O1"));
    }

    @Test
    void customerCannotManageDriversOrDeliveryStatuses() throws Exception {
        String before = Files.readString(directory.resolve("orders.txt"));
        String output = runMain("customer\ncustomer123\n7\n8\n9\nO1\n10\nO1\n0\n");
        assertTrue(output.contains("Only a manager can manage drivers"));
        assertTrue(output.contains("Only a manager can send orders out for delivery"));
        assertTrue(output.contains("Only a manager can mark orders delivered"));
        assertFalse(output.contains("7. View drivers"));
        assertEquals(before, Files.readString(directory.resolve("orders.txt")));
    }

    @Test
    void invalidStrategyOrUnknownOrderCanBeRetriedWithoutSaving() throws Exception {
        String before = Files.readString(directory.resolve("orders.txt"));
        String output = runMain("manager\nmanager123\n8\nO1\n3\n8\nmissing\n1\n0\n");
        assertTrue(output.contains("Invalid driver selection strategy"));
        assertTrue(output.contains("Order not found"));
        assertEquals(before, Files.readString(directory.resolve("orders.txt")));
        assertFalse(output.contains("Notification to customer:"));
    }
}
