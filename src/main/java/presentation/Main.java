package presentation;

import application.usecase.AuthService;
import application.usecase.CatalogService;
import application.usecase.CheckoutService;
import application.usecase.CustomerNotificationObserver;
import application.usecase.DriverAssignmentService;
import application.usecase.OrderEventPublisher;
import application.usecase.OrderService;
import domain.model.Driver;
import domain.model.ExpressOrder;
import domain.model.MenuItem;
import domain.model.Order;
import domain.model.OrderItem;
import domain.model.OrderType;
import domain.model.Restaurant;
import domain.model.Role;
import domain.model.ScheduledOrder;
import domain.model.StandardOrder;
import domain.model.User;
import domain.policy.DeliveryPricingStrategy;
import domain.policy.DiscountStrategy;
import domain.policy.DriverSelectionStrategy;
import domain.policy.FastestDriverStrategy;
import domain.policy.NearestDriverStrategy;
import domain.policy.PricingStrategy;
import infrastructure.notification.NotificationFactory;
import infrastructure.notification.OperationsNotificationObserver;
import infrastructure.payment.CashPaymentService;
import infrastructure.persistence.FileDeliveryPolicy;
import infrastructure.persistence.FileDriverRepository;
import infrastructure.persistence.FileOrderRepository;
import infrastructure.persistence.FileRestaurantRepository;
import infrastructure.persistence.FileUserRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
public class Main {
private static final BigDecimal DELIVERY_RATE_PER_KM =
        new BigDecimal("2.00");
    public static void main(String[] args) {
        Path dataDirectory = args.length == 0 ? Path.of("data") : Path.of(args[0]);
        FileUserRepository users = new FileUserRepository(dataDirectory.resolve("users.txt"));
        AuthService auth = new AuthService(users);
        FileRestaurantRepository restaurants = new FileRestaurantRepository(
                dataDirectory.resolve("restaurants.txt"), dataDirectory.resolve("menu-items.txt"));
        CatalogService catalog = new CatalogService(restaurants);
        FileOrderRepository orderStorage = new FileOrderRepository(dataDirectory.resolve("orders.txt"));
        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println("Smart Food Delivery Management System");
            User user = login(scanner, auth);
            if (user == null) {
                return;
            }
            Map<String, String> notificationSettings = NotificationFactory.loadSettings(Path.of("."), System.getenv());
            OrderEventPublisher events = new OrderEventPublisher(List.of(
                    new CustomerNotificationObserver(NotificationFactory.create(users, notificationSettings)),
                    new OperationsNotificationObserver()));
            DriverAssignmentService assignments = new DriverAssignmentService(
                    new FileDriverRepository(dataDirectory.resolve("drivers.txt"), orderStorage), orderStorage, events);
            CheckoutService checkout = new CheckoutService(orderStorage,
                    DeliveryPricingStrategy.perKm(DELIVERY_RATE_PER_KM), new CashPaymentService());
            OrderService orders = null;
            while (true) {
                System.out.println("\n1. View restaurants\n2. View menu"
                        + "\n3. Place order\n4. View order\n5. Cancel order");
                if (user.getRole() == Role.MANAGER) {
                    System.out.println("6. Start preparation\n7. View drivers\n8. Assign driver"
                            + "\n9. Send out for delivery\n10. Mark delivered\n11. Confirm order\n12. Mark ready");
                }
                if (user.getRole() == Role.CUSTOMER) {
                    System.out.println("13. Calculate bill\n14. Pay cash\n15. Place typed order");
                }
                System.out.println("0. Exit");
                String choice = readInput(scanner, "Choose: ");
                if (choice == null || choice.equals("0")) {
                    return;
                }
                try {
                    if (List.of("3", "4", "5", "6", "9", "10", "11", "12", "15").contains(choice) && orders == null) {
                        orders = new OrderService(restaurants,
                                orderStorage, FileDeliveryPolicy.load(dataDirectory.resolve("delivery-policy.txt")), events, Clock.systemUTC());
                    }
                    switch (choice) {
                    case "1" -> showRestaurants(catalog);
                    case "2" -> {
                        showRestaurants(catalog);
                        String id = readInput(scanner, "Restaurant ID: ");
                        if (id == null) {
                            return;
                        }
                        showMenu(catalog, id);
                    }
                    case "3" -> placeOrder(scanner, catalog, orders, user);
                    case "15" -> placeTypedOrder(scanner, catalog, orders, user);
                    case "4", "5", "6", "9", "10", "11", "12" -> {
                        String id = readInput(scanner, "Order ID: ");
                        if (id == null) {
                            return;
                        }
                        Order order = switch (choice) {
                            case "4" -> orders.getOrder(user, id.trim());
                            case "5" -> orders.cancelOrder(user, id.trim());
                            case "6" -> orders.startPreparation(user, id.trim());
                            case "9" -> orders.sendOutForDelivery(user, id.trim());
                            case "11" -> orders.confirmOrder(user, id.trim());
                            case "12" -> orders.markReady(user, id.trim());
                            default -> orders.markDelivered(user, id.trim());
                        };
                        printOrder(order);
                    }
                    case "13" -> calculateBill(scanner, checkout, user);
                    case "14" -> {
                        String id = readInput(scanner, "Order ID: ");
                        String cash = readInput(scanner, "Cash received (NIS): ");
                        if (id != null && cash != null) {
                            printOrder(checkout.payCash(user, id.trim(), new BigDecimal(cash.trim())));
                        }
                    }
                    case "7" -> showDrivers(assignments, user);
                    case "8" -> assignDriver(scanner, assignments, user);
                    default -> System.out.println("Invalid choice");
                    }
                } catch (IllegalArgumentException e) {
                    System.out.println(e.getMessage());
                }
            }
        } catch (IllegalStateException e) {
            System.out.println("Data error: " + e.getMessage());
        }
    }

    private static void calculateBill(Scanner scanner, CheckoutService checkout, User user) {
        String id = readInput(scanner, "Order ID: ");
        String distance = readInput(scanner, "Delivery distance (km): ");
        System.out.println("1. Normal\n2. Peak hour\n3. Express\n4. Promotional (10%)");
        String choice = readInput(scanner, "Pricing: ");
        if (id == null || distance == null || choice == null) {
            return;
        }
        PricingStrategy pricing = switch (choice.trim()) {
            case "1" -> PricingStrategy.NORMAL;
            case "2" -> PricingStrategy.PEAK_HOUR;
            case "3" -> PricingStrategy.EXPRESS;
            case "4" -> PricingStrategy.promotional(DiscountStrategy.percentage(BigDecimal.TEN));
            default -> throw new IllegalArgumentException("Invalid pricing strategy");
        };
        printOrder(checkout.priceOrder(user, id.trim(), new BigDecimal(distance.trim()), pricing));
    }

    private static User login(Scanner scanner, AuthService auth) {
        while (true) {
            String username = readInput(scanner, "Username (0 to exit): ");
            if (username == null || username.equals("0")) {
                return null;
            }
            String password = readInput(scanner, "Password: ");
            if (password == null) {
                return null;
            }
            try {
                User user = auth.login(username, password);
                System.out.println("Login successful: " + user.getUsername() + " (" + user.getRole() + ")");
                return user;
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private static void showRestaurants(CatalogService catalog) {
        List<Restaurant> restaurants = catalog.getOpenRestaurants();
        if (restaurants.isEmpty()) {
            System.out.println("No open restaurants");
        }
        for (Restaurant restaurant : restaurants) {
            System.out.println(restaurant.getId() + " - " + restaurant.getName());
        }
    }

    private static void showMenu(CatalogService catalog, String id) {
        try {
            printMenu(catalog.getAvailableMenu(id));
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static void printMenu(List<MenuItem> menu) {
        if (menu.isEmpty()) {
            System.out.println("No available items");
        }
        for (MenuItem item : menu) {
            System.out.println(item.getId() + " - " + item.getName() + " - " + item.getPrice().toPlainString() + " NIS");
        }
    }

    private static void placeTypedOrder(Scanner scanner, CatalogService catalog, OrderService orders, User user) {
        if (user.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException("A customer login is required");
        }
        System.out.println("1. Standard\n2. Express\n3. Scheduled");
        String choice = readInput(scanner, "Order type: ");
        if (choice == null) return;
        OrderType type;
        switch (choice.trim()) {
            case "1" -> type = new StandardOrder();
            case "2" -> type = new ExpressOrder();
            case "3" -> {
                String entered = readInput(scanner, "Delivery time (ISO-8601, e.g. 2027-01-01T12:00:00+02:00): ");
                if (entered == null) return;
                try {
                    type = new ScheduledOrder(OffsetDateTime.parse(entered.trim()).toInstant());
                } catch (DateTimeParseException e) {
                    throw new IllegalArgumentException("Enter a valid delivery date, time and UTC offset");
                }
            }
            default -> throw new IllegalArgumentException("Invalid order type");
        }
        String enteredDistance = readInput(scanner, "Delivery distance (km): ");
        if (enteredDistance == null) return;
        placeOrder(scanner, catalog, orders, user, type, new BigDecimal(enteredDistance.trim()));
    }

    private static void placeOrder(Scanner scanner, CatalogService catalog, OrderService orders, User user) {
        placeOrder(scanner, catalog, orders, user, new StandardOrder(), BigDecimal.ZERO);
    }

    private static void placeOrder(Scanner scanner, CatalogService catalog, OrderService orders, User user,
                                    OrderType type, BigDecimal distance) {
        if (user.getRole() != Role.CUSTOMER) {
            throw new IllegalArgumentException("A customer login is required");
        }
        showRestaurants(catalog);
        String restaurantId = readInput(scanner, "Restaurant ID: ");
        if (restaurantId == null) {
            return;
        }
        restaurantId = restaurantId.trim();
        List<MenuItem> menu = catalog.getAvailableMenu(restaurantId);
        printMenu(menu);
        Map<String, Integer> quantities = new LinkedHashMap<>();
        while (true) {
            String itemId = readInput(scanner, "Item ID (0 to finish): ");
            if (itemId == null) {
                return;
            }
            itemId = itemId.trim();
            if (itemId.equals("0")) {
                break;
            }
            String enteredQuantity = readInput(scanner, "Quantity: ");
            if (enteredQuantity == null) {
                return;
            }
            int quantity;
            try {
                quantity = Integer.parseInt(enteredQuantity.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Quantity must be a positive whole number");
            }
            if (quantity <= 0) {
                throw new IllegalArgumentException("Quantity must be a positive whole number");
            }
            if (quantities.putIfAbsent(itemId, quantity) != null) {
                throw new IllegalArgumentException("Enter each item once with its full quantity");
            }
        }
        String address = readInput(scanner, "Delivery address (city;street;building): ");
        if (address != null) {
            printOrder(orders.placeOrder(user, restaurantId, quantities, address.trim(), type, distance));
        }
    }

    private static void showDrivers(DriverAssignmentService assignments, User user) {
        List<Driver> drivers = assignments.getDrivers(user);
        if (drivers.isEmpty()) {
            System.out.println("No drivers registered");
        }
        for (Driver driver : drivers) {
            System.out.println(driver.id() + " - " + driver.name() + " - " + driver.status()
                    + " - " + driver.restaurantId() + " - " + driver.distanceKm().toPlainString()
                    + " km - " + driver.pickupMinutes() + " min - " + driver.type().name());
        }
    }

    private static void assignDriver(Scanner scanner, DriverAssignmentService assignments, User user) {
        if (user.getRole() != Role.MANAGER) {
            throw new IllegalArgumentException("Only a manager can manage drivers");
        }
        String id = readInput(scanner, "Order ID: ");
        if (id == null) {
            return;
        }
        System.out.println("1. Nearest driver\n2. Fastest driver");
        String choice = readInput(scanner, "Strategy: ");
        if (choice == null) {
            return;
        }
        DriverSelectionStrategy strategy = switch (choice.trim()) {
            case "1" -> new NearestDriverStrategy();
            case "2" -> new FastestDriverStrategy();
            default -> throw new IllegalArgumentException("Invalid driver selection strategy");
        };
        printOrder(assignments.assignDriver(user, id.trim(), strategy));
    }

    private static void printOrder(Order order) {
        System.out.println("Order ID: " + order.getId());
        System.out.println("Customer: " + order.getCustomerUsername());
        System.out.println("Restaurant: " + order.getRestaurantId());
        System.out.println("Address: " + order.getDeliveryAddress());
        System.out.println("Order type: " + order.getType().name());
        System.out.println("Distance: " + order.getDistanceKm() + " km");
        if (order.getType().scheduledTime() != null) {
            System.out.println("Scheduled delivery: " + order.getType().scheduledTime());
        }
        System.out.println("Status: " + order.getStatus());
        System.out.println("Driver: " + (order.getDriverId() == null ? "Not assigned" : order.getDriverId()));
        for (OrderItem item : order.getItems()) {
            System.out.println(item.name() + " x " + item.quantity() + " @ "
                    + item.unitPrice().toPlainString() + " = " + item.subtotal().toPlainString() + " NIS");
        }
        if (order.getBill() != null) {
            System.out.println("Pricing: " + order.getBill().pricing());
            System.out.println("Delivery fee: " + order.getBill().deliveryFee() + " NIS");
            System.out.println("Discount: " + order.getBill().discount() + " NIS");
            System.out.println("Final bill: " + order.getBill().total() + " NIS");
        }
        System.out.println("Payment: " + order.getPaymentStatus());
        System.out.println("Total: " + order.getTotal().toPlainString() + " NIS");
    }

    private static String readInput(Scanner scanner, String prompt) {
        System.out.print(prompt);
        return scanner.hasNextLine() ? scanner.nextLine() : null;
    }
}
