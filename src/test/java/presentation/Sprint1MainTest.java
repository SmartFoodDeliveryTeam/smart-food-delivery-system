package presentation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock("console")
class Sprint1MainTest {
    @TempDir
    Path dataDirectory;

    @BeforeEach
    void setUpFiles() throws IOException {
        Files.writeString(dataDirectory.resolve("delivery-policy.txt"),
                "deliveryZone=Nablus\nrestaurantIds=R1,R3\nminimumOrderValue=20.00\n");
        Files.writeString(dataDirectory.resolve("users.txt"),
                "customer|customer123|CUSTOMER\nmanager|manager123|MANAGER\n");
        Files.writeString(dataDirectory.resolve("restaurants.txt"),
                "R1|Olive Kitchen|true\nR2|Pizza House|false\nR3|Burger Corner|true\n");
        Files.writeString(dataDirectory.resolve("menu-items.txt"),
                "R1|Shawarma|18.00|true\nR1|Salad|10.50|true\nR1|Soup|8.00|false\n"
                + "R2|Pizza|30.00|true\nR3|Burger|22.00|true\nR3|Fries|7.00|true\n");
    }

    private String runMain(String input) {
        InputStream originalInput = System.in;
        PrintStream originalOutput = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream capture = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
            System.setOut(capture);
            Main.main(new String[]{dataDirectory.toString()});
        } finally {
            System.setIn(originalInput);
            System.setOut(originalOutput);
        }
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void customerBrowsesOpenRestaurantsAndAvailableMenu() {
        String output = runMain("customer\ncustomer123\n1\n2\nR1\n0\n");
        assertTrue(output.contains("Login successful: customer (CUSTOMER)"));
        assertTrue(output.contains("R1 - Olive Kitchen"));
        assertTrue(output.contains("R3 - Burger Corner"));
        assertFalse(output.contains("R2 - Pizza House"));
        assertTrue(output.contains("Shawarma - 18.00 NIS"));
        assertTrue(output.contains("Salad - 10.50 NIS"));
        assertFalse(output.contains("Soup -"));
    }

    @Test
    void managerCanBrowseAnotherRestaurantMenu() {
        String output = runMain("manager\nmanager123\n2\nR3\n0\n");
        assertTrue(output.contains("Login successful: manager (MANAGER)"));
        assertTrue(output.contains("Burger - 22.00 NIS"));
        assertTrue(output.contains("Fries - 7.00 NIS"));
    }

    @Test
    void invalidLoginCanBeRetried() {
        String output = runMain("customer\nwrong\ncustomer\ncustomer123\n0\n");
        assertTrue(output.contains("Invalid username or password"));
        assertTrue(output.contains("Login successful: customer (CUSTOMER)"));
    }

    @Test
    void invalidChoiceDoesNotStopBrowsing() {
        String output = runMain("customer\ncustomer123\n1.\n1\n0\n");
        assertTrue(output.contains("Invalid choice"));
        assertTrue(output.contains("R1 - Olive Kitchen"));
    }

    @Test
    void closedAndUnknownRestaurantShowErrorsAndAllowRetry() {
        String output = runMain("customer\ncustomer123\n2\nR2\n2\n1\n2\nR1\n0\n");
        assertTrue(output.contains("Restaurant is closed"));
        assertTrue(output.contains("Restaurant not found"));
        assertTrue(output.contains("Shawarma - 18.00 NIS"));
    }

    @Test
    void zeroExitsBeforeLogin() {
        String output = runMain("0\n");
        assertFalse(output.contains("Login successful"));
        assertFalse(output.contains("1. View restaurants"));
    }

    @Test
    void endOfInputBeforeUsernameExitsCleanly() {
        String output = runMain("");
        assertTrue(output.contains("Username (0 to exit):"));
        assertFalse(output.contains("Password:"));
    }

    @Test
    void endOfInputBeforePasswordExitsCleanly() {
        String output = runMain("customer\n");
        assertTrue(output.contains("Password:"));
        assertFalse(output.contains("Login successful"));
    }

    @Test
    void endOfInputAfterLoginExitsCleanly() {
        String output = runMain("customer\ncustomer123\n");
        assertTrue(output.contains("Choose:"));
        assertFalse(output.contains("Invalid choice"));
    }

    @Test
    void endOfInputBeforeRestaurantIdExitsCleanly() {
        String output = runMain("customer\ncustomer123\n2\n");
        assertTrue(output.contains("Restaurant ID:"));
        assertFalse(output.contains("Restaurant not found"));
    }

    @Test
    void emptyRestaurantFileShowsNoOpenRestaurants() throws IOException {
        Files.writeString(dataDirectory.resolve("restaurants.txt"), "");
        Files.writeString(dataDirectory.resolve("menu-items.txt"), "");
        assertTrue(runMain("customer\ncustomer123\n1\n0\n").contains("No open restaurants"));
    }

    @Test
    void emptyMenuShowsNoAvailableItems() throws IOException {
        Files.writeString(dataDirectory.resolve("menu-items.txt"), "");
        assertTrue(runMain("customer\ncustomer123\n2\nR1\n0\n").contains("No available items"));
    }

    @Test
    void unreadableUserFileShowsDataError() throws IOException {
        Files.delete(dataDirectory.resolve("users.txt"));
        String output = runMain("customer\ncustomer123\n");
        assertTrue(output.contains("Data error: Cannot read users file"));
        assertFalse(output.contains("Login successful"));
    }

    @Test
    void malformedRestaurantFileShowsDataError() throws IOException {
        Files.writeString(dataDirectory.resolve("restaurants.txt"), "broken");
        assertTrue(runMain("customer\ncustomer123\n1\n").contains("Data error: Invalid restaurant or menu data"));
    }

}
