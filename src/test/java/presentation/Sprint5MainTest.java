package presentation;

import domain.model.Order;
import domain.model.PaymentStatus;
import infrastructure.persistence.FileOrderRepository;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import static org.junit.jupiter.api.Assertions.*;

@ResourceLock("console")
class Sprint5MainTest {
    @TempDir Path directory;

    @BeforeEach
    void setUp() throws Exception {
        Files.writeString(directory.resolve("users.txt"), "customer|pw|CUSTOMER\nmanager|pw|MANAGER\n");
        Files.writeString(directory.resolve("restaurants.txt"), "R1|Kitchen|true\n");
        Files.writeString(directory.resolve("menu-items.txt"), "R1|M1|Meal|20.00|true\n");
        Files.writeString(directory.resolve("delivery-policy.txt"), "deliveryZone=Nablus\nrestaurantIds=R1\nminimumOrderValue=20\n");
        Files.writeString(directory.resolve("drivers.txt"), "D1|Driver|AVAILABLE|R1|1|2|BICYCLE|\n");
    }

    private String run(String input) {
        InputStream previousIn = System.in;
        PrintStream previousOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(capture);
            Main.main(new String[]{directory.toString()});
        } finally {
            System.setIn(previousIn);
            System.setOut(previousOut);
        }
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void customerCreatesExpressPricesPaysAndManagerCompletesLifecycle() {
        String output = run("customer\npw\n15\n2\n3\nR1\nM1\n2\n0\nNablus;Street;1\n0\n");
        assertTrue(output.contains("Order type: EXPRESS"));
        FileOrderRepository orders = new FileOrderRepository(directory.resolve("orders.txt"));
        String id = orders.findAll().get(0).getId();
        String bill = run("customer\npw\n13\n" + id + "\n3\n1\n14\n" + id + "\n60\n0\n");
        assertTrue(bill.contains("Delivery fee: 11.00 NIS"));
        assertTrue(bill.contains("Final bill: 51.00 NIS"));
        assertEquals(PaymentStatus.PAID, orders.findById(id).orElseThrow().getPaymentStatus());
        String delivered = run("manager\npw\n11\n" + id + "\n6\n" + id + "\n12\n" + id
                + "\n8\n" + id + "\n1\n9\n" + id + "\n10\n" + id + "\n0\n");
        assertTrue(delivered.contains("Status: DELIVERED"));
        assertTrue(delivered.contains("Notification to restaurant R1"));
        assertTrue(delivered.contains("Notification to driver D1"));
        Order restored = orders.findById(id).orElseThrow();
        assertEquals("EXPRESS", restored.getType().name());
        assertEquals(PaymentStatus.PAID, restored.getPaymentStatus());
    }

    @Test
    void scheduledInputsAndInvalidChoicesAreHandledWithoutSaving() {
        for (String input : new String[]{"3\nnot-a-date\n", "3\n2020-01-01T12:00:00+02:00\n1\nR1\nM1\n1\n0\nNablus;Street;1\n", "9\n"}) {
            String output = run("customer\npw\n15\n" + input + "0\n");
            assertFalse(output.contains("Order ID:"));
        }
        assertTrue(new FileOrderRepository(directory.resolve("orders.txt")).findAll().isEmpty());
        assertTrue(run("manager\npw\n15\n0\n").contains("A customer login is required"));
        assertTrue(run("customer\npw\n15\n3\n2099-01-01T12:00:00+02:00\n2\nR1\nM1\n1\n0\nNablus;Street;1\n0\n")
                .contains("Order type: SCHEDULED"));
    }

    @Test
    void pricingChoicesAndInvalidCashLeaveStoredOrderConsistent() {
        run("customer\npw\n3\nR1\nM1\n1\n0\nNablus;Street;1\n0\n");
        String id = new FileOrderRepository(directory.resolve("orders.txt")).findAll().get(0).getId();
        assertTrue(run("customer\npw\n13\n" + id + "\n1\n9\n0\n").contains("Invalid pricing strategy"));
        assertTrue(run("customer\npw\n13\n" + id + "\n1\n4\n14\n" + id + "\n1\n0\n")
                .contains("Cash received must cover the final bill"));
        assertTrue(run("customer\npw\n13\n" + id + "\n1\n2\n0\n").contains("Only unbilled pending orders"));
        assertTrue(run("customer\npw\n13\n" + id + "\n1\n3\n0\n").contains("Only unbilled pending orders"));
        assertTrue(run("customer\npw\n13\n" + id + "\n1\n1\n0\n").contains("Only unbilled pending orders"));
    }
}
