package infrastructure.persistence;

import application.port.OrderRepository;
import domain.model.Order;
import domain.model.OrderItem;
import domain.model.OrderStatus;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FileOrderRepository implements OrderRepository {
    private final Path file;

    public FileOrderRepository(Path file) {
        this.file = file.toAbsolutePath();
    }

    @Override
    public synchronized Optional<Order> findById(String id) {
        return Optional.ofNullable(readOrders().get(id));
    }

    @Override
    public synchronized void save(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Order is required");
        }
        Map<String, Order> orders = readOrders();
        orders.put(order.getId(), order);
        List<String> rows = orders.values().stream().map(this::serialize).toList();
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(), "orders-", ".tmp");
            Files.write(temporary, rows, StandardCharsets.UTF_8);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot save orders file: " + file, e);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    temporary.toFile().deleteOnExit();
                }
            }
        }
    }

    private Map<String, Order> readOrders() {
        Map<String, Order> orders = new LinkedHashMap<>();
        if (Files.notExists(file)) {
            return orders;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = line.split("\\|", -1);
                if (fields.length < 9 || (fields.length - 5) % 4 != 0) {
                    throw new IllegalArgumentException("Wrong number of order fields");
                }
                List<OrderItem> items = new ArrayList<>();
                for (int i = 5; i < fields.length; i += 4) {
                    items.add(new OrderItem(decode(fields[i]), decode(fields[i + 1]),
                            new BigDecimal(fields[i + 2]), Integer.parseInt(fields[i + 3])));
                }
                Order order = new Order(decode(fields[0]), decode(fields[1]), decode(fields[2]),
                        decode(fields[3]), items, OrderStatus.valueOf(fields[4]));
                if (orders.putIfAbsent(order.getId(), order) != null) {
                    throw new IllegalArgumentException("Duplicate order ID");
                }
            }
            return orders;
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot read orders file: " + file, e);
        }
    }

    private String serialize(Order order) {
        StringBuilder row = new StringBuilder(encode(order.getId())).append('|')
                .append(encode(order.getCustomerUsername())).append('|')
                .append(encode(order.getRestaurantId())).append('|')
                .append(encode(order.getDeliveryAddress())).append('|').append(order.getStatus());
        for (OrderItem item : order.getItems()) {
            row.append('|').append(encode(item.itemId())).append('|').append(encode(item.name()))
                    .append('|').append(item.unitPrice().toPlainString()).append('|').append(item.quantity());
        }
        return row.toString();
    }

    private String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }
}
