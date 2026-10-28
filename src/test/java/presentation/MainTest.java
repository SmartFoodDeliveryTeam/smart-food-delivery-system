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
class MainTest {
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

    private String createOrder() {
        String output = runMain("customer\ncustomer123\n3\nR1\nShawarma\n2\nSalad\n1\n0\nNablus;Main Street;12\n0\n");
        assertTrue(output.contains("Status: PENDING"), output);
        assertTrue(output.contains("Total: 46.50 NIS"), output);
        var matcher = java.util.regex.Pattern.compile("Order ID: ([a-f0-9-]{36})").matcher(output);
        assertTrue(matcher.find(), output);
        return matcher.group(1);
    }

    @Test
    void customerCreatesViewsAndCancelsPersistedOrderAfterRestart() {
        String id = createOrder();
        String output = runMain("customer\ncustomer123\n4\n" + id + "\n5\n" + id
                + "\n4\n" + id + "\n5\n" + id + "\n0\n");
        assertTrue(output.contains("Status: PENDING"));
        assertTrue(output.contains("Status: CANCELLED"));
        assertTrue(output.contains("Total: 46.50 NIS"));
        assertTrue(output.contains("Order is already cancelled"));
        var saved = new infrastructure.persistence.FileOrderRepository(dataDirectory.resolve("orders.txt"))
                .findById(id).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(domain.model.OrderStatus.CANCELLED, saved.getStatus());
    }

    @Test
    void managerStartsPreparationAndCustomerCannotCancelIt() throws IOException {
        String id = createOrder();
        String managerOutput = runMain("manager\nmanager123\n4\n" + id + "\n6\n" + id + "\n0\n");
        assertTrue(managerOutput.contains("6. Start preparation"));
        assertTrue(managerOutput.contains("Status: PREPARING"));
        String before = Files.readString(dataDirectory.resolve("orders.txt"));
        String customerOutput = runMain("customer\ncustomer123\n5\n" + id + "\n0\n");
        assertTrue(customerOutput.contains("cannot be cancelled after preparation has started"));
        org.junit.jupiter.api.Assertions.assertEquals(before, Files.readString(dataDirectory.resolve("orders.txt")));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"abc", "1.5", "0", "-2", "2147483648", ""})
    void invalidQuantityDoesNotSaveAndUserCanContinue(String quantity) {
        String output = runMain("customer\ncustomer123\n3\nR1\nShawarma\n" + quantity + "\n1\n0\n");
        assertTrue(output.contains("Quantity must be a positive whole number"));
        assertTrue(output.contains("R1 - Olive Kitchen"));
        assertFalse(Files.exists(dataDirectory.resolve("orders.txt")));
    }

    @Test
    void rejectsDuplicateSelectionAndEmptyOrder() {
        String duplicate = runMain("customer\ncustomer123\n3\nR1\nShawarma\n1\nShawarma\n2\n0\n");
        assertTrue(duplicate.contains("Enter each item once with its full quantity"));
        String empty = runMain("customer\ncustomer123\n3\nR1\n0\nNablus;Street;12\n0\n");
        assertTrue(empty.contains("Order must contain at least one item"));
        assertFalse(Files.exists(dataDirectory.resolve("orders.txt")));
    }

    @Test
    void managerCannotPlaceOrderAndCustomerCannotStartPreparation() {
        assertTrue(runMain("manager\nmanager123\n3\n0\n").contains("A customer login is required"));
        assertTrue(runMain("customer\ncustomer123\n6\nO1\n0\n")
                .contains("Only a manager can start preparation"));
    }

    @Test
    void nonexistentOrderShowsErrorAndReturnsToMenu() {
        String output = runMain("customer\ncustomer123\n4\nmissing\n5\nmissing\n1\n0\n");
        assertTrue(output.contains("Order not found"));
        assertTrue(output.contains("R1 - Olive Kitchen"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {
        "3\n", "3\nR1\n", "3\nR1\nShawarma\n", "3\nR1\nShawarma\n2\n0\n", "4\n"
    })
    void unfinishedOrderOrLookupAtEndOfInputDoesNotSave(String input) {
        runMain("customer\ncustomer123\n" + input);
        assertFalse(Files.exists(dataDirectory.resolve("orders.txt")));
    }

    @Test
    void canOrderWithNewItemIds() throws IOException {
        Files.writeString(dataDirectory.resolve("menu-items.txt"), "R1|M1|Shawarma|18.00|true\n");
        String output = runMain("customer\ncustomer123\n3\nR1\nM1\n2\n0\nNablus;Street;12\n0\n");
        assertTrue(output.contains("M1 - Shawarma - 18.00 NIS"));
        assertTrue(output.contains("Total: 36.00 NIS"));
    }

    @Test
    void missingPolicyReportsDataError() throws IOException {
        Files.delete(dataDirectory.resolve("delivery-policy.txt"));
        assertTrue(runMain("customer\ncustomer123\n3\n").contains("Cannot load delivery policy"));
    }
}
