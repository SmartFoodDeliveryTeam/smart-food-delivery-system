package infrastructure.persistence;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import application.port.RestaurantRepository;
import domain.model.MenuItem;
import domain.model.Restaurant;

public class FileRestaurantRepository implements RestaurantRepository {
    private final Path restaurantsFile;
    private final Path menuFile;

    public FileRestaurantRepository(Path restaurantsFile, Path menuFile) {
        this.restaurantsFile = restaurantsFile;
        this.menuFile = menuFile;
    }

    @Override
    public List<Restaurant> findAll() {
        Map<String, String[]> restaurants = new LinkedHashMap<>();
        Map<String, List<MenuItem>> menus = new HashMap<>();
        try {
            for (String[] fields : readRows(restaurantsFile, 3)) {
                String id = fields[0];
                if (restaurants.putIfAbsent(id, fields) != null) {
                    throw new IllegalArgumentException("Duplicate restaurant ID: " + id);
                }
                menus.put(id, new ArrayList<>());
            }
            for (String[] fields : readRows(menuFile, 4, 5)) {
                List<MenuItem> menu = menus.get(fields[0]);
                if (menu == null) {
                    throw new IllegalArgumentException("Unknown restaurant ID: " + fields[0]);
                }
                int offset = fields.length == 5 ? 1 : 0;
                String itemId = fields[1];
                if (menu.stream().anyMatch(item -> item.getId().equals(itemId))) {
                    throw new IllegalArgumentException("Duplicate item ID in restaurant: " + itemId);
                }
                menu.add(new MenuItem(itemId, fields[1 + offset], new BigDecimal(fields[2 + offset]),
                        parseBoolean(fields[3 + offset])));
            }
            List<Restaurant> result = new ArrayList<>();
            for (String[] fields : restaurants.values()) {
                result.add(new Restaurant(fields[0], fields[1], parseBoolean(fields[2]), menus.get(fields[0])));
            }
            return List.copyOf(result);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read restaurant or menu file", e);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Invalid restaurant or menu data: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Restaurant> findById(String id) {
        return findAll().stream()
                .filter(restaurant -> restaurant.getId().equals(id))
                .findFirst();
    }

    private List<String[]> readRows(Path file, int... columnCounts) throws IOException {
        List<String[]> rows = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.isBlank()) {
                continue;
            }
            String[] fields = line.split("\\|", -1);
            if (java.util.Arrays.stream(columnCounts).noneMatch(count -> fields.length == count)) {
                throw new IllegalArgumentException("Wrong number of fields in " + file.getFileName());
            }
            rows.add(fields);
        }
        return rows;
    }

    private boolean parseBoolean(String value) {
        if (!value.equals("true") && !value.equals("false")) {
            throw new IllegalArgumentException("Expected true or false");
        }
        return Boolean.parseBoolean(value);
    }
}
