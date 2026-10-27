package presentation;

import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

import application.usecase.AuthService;
import application.usecase.CatalogService;
import domain.model.MenuItem;
import domain.model.Restaurant;
import domain.model.User;
import infrastructure.persistence.FileRestaurantRepository;
import infrastructure.persistence.FileUserRepository;

public class Main {
    public static void main(String[] args) {
        Path dataDirectory = args.length == 0 ? Path.of("data") : Path.of(args[0]);
        AuthService auth = new AuthService(new FileUserRepository(dataDirectory.resolve("users.txt")));
        CatalogService catalog = new CatalogService(new FileRestaurantRepository(
                dataDirectory.resolve("restaurants.txt"), dataDirectory.resolve("menu-items.txt")));

        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println("Smart Food Delivery Management System");
            if (!login(scanner, auth)) {
                return;
            }
            while (true) {
                System.out.println("\n1. View restaurants\n2. View menu\n0. Exit");
                String choice = readInput(scanner, "Choose: ");
                if (choice == null || choice.equals("0")) {
                    return;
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
                    default -> System.out.println("Invalid choice");
                }
            }
        } catch (IllegalStateException e) {
            System.out.println("Data error: " + e.getMessage());
        }
    }

    private static boolean login(Scanner scanner, AuthService auth) {
        while (true) {
            String username = readInput(scanner, "Username (0 to exit): ");
            if (username == null || username.equals("0")) {
                return false;
            }
            String password = readInput(scanner, "Password: ");
            if (password == null) {
                return false;
            }
            try {
                User user = auth.login(username, password);
                System.out.println("Login successful: " + user.getUsername() + " (" + user.getRole() + ")");
                return true;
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
            List<MenuItem> menu = catalog.getAvailableMenu(id);
            if (menu.isEmpty()) {
                System.out.println("No available items");
            }
            for (MenuItem item : menu) {
                System.out.println(item.getName() + " - " + item.getPrice().toPlainString() + " NIS");
            }
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static String readInput(Scanner scanner, String prompt) {
        System.out.print(prompt);
        return scanner.hasNextLine() ? scanner.nextLine() : null;
    }
}
