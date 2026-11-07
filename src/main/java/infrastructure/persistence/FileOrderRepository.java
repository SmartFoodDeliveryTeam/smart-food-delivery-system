package infrastructure.persistence;

import application.port.OrderRepository;
import domain.model.*;
import domain.model.Bill;
import domain.model.OrderItem;
import domain.model.OrderStatus;
import domain.model.PaymentStatus;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DateTimeException;
import java.time.Instant;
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
    public synchronized List<Order> findAll() {
        return List.copyOf(readOrders().values());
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
                boolean typed = fields[0].equals("v4");
                boolean priced = typed || fields[0].equals("v3");
                boolean versioned = priced || fields[0].equals("v2");
                int itemStart = typed ? 15 : priced ? 14 : versioned ? 7 : 5;
                if (fields.length < itemStart + 4 || (fields.length - itemStart) % 4 != 0) {
                    throw new IllegalArgumentException("Wrong number of order fields");
                }
                List<OrderItem> items = new ArrayList<>();
                for (int i = itemStart; i < fields.length; i += 4) {
                    items.add(new OrderItem(decode(fields[i]), decode(fields[i + 1]),
                            new BigDecimal(fields[i + 2]), Integer.parseInt(fields[i + 3])));
                }
                int offset = versioned ? 1 : 0;
                String driverId = versioned && !fields[6].isEmpty() ? decode(fields[6]) : null;
                Order order = new Order(decode(fields[offset]), decode(fields[offset + 1]), decode(fields[offset + 2]),
                        decode(fields[offset + 3]), items, OrderStatus.valueOf(fields[offset + 4]), driverId,
                        priced && !fields[7].isEmpty() ? new Bill(new BigDecimal(fields[7]), new BigDecimal(fields[8]),
                                new BigDecimal(fields[9]), decode(fields[10])) : null,
                        priced ? PaymentStatus.valueOf(fields[11]) : PaymentStatus.UNPAID,
                        priced ? new BigDecimal(fields[12]) : BigDecimal.ZERO,
                        typed ? parseType(fields[13], fields[14]) : new StandardOrder());
                if (orders.putIfAbsent(order.getId(), order) != null) {
                    throw new IllegalArgumentException("Duplicate order ID");
                }
            }
            return orders;
        } catch (IOException | IllegalArgumentException | DateTimeException e) {
            throw new IllegalStateException("Cannot read orders file: " + file, e);
        }
    }

    private String serialize(Order order) {
        StringBuilder row = new StringBuilder("v4|").append(encode(order.getId())).append('|')
                .append(encode(order.getCustomerUsername())).append('|')
                .append(encode(order.getRestaurantId())).append('|')
                .append(encode(order.getDeliveryAddress())).append('|').append(order.getStatus()).append('|')
                .append(order.getDriverId() == null ? "" : encode(order.getDriverId()));
        Bill bill = order.getBill();
        row.append('|').append(bill == null ? "" : bill.subtotal()).append('|')
                .append(bill == null ? "" : bill.deliveryFee()).append('|')
                .append(bill == null ? "" : bill.discount()).append('|')
                .append(bill == null ? "" : encode(bill.pricing())).append('|')
                .append(order.getPaymentStatus()).append('|').append(order.getDistanceKm()).append('|').append(order.getType().name()).append('|')
                .append(order.getType().scheduledTime() == null ? "" : order.getType().scheduledTime());
        for (OrderItem item : order.getItems()) {
            row.append('|').append(encode(item.itemId())).append('|').append(encode(item.name()))
                    .append('|').append(item.unitPrice().toPlainString()).append('|').append(item.quantity());
        }
        return row.toString();
    }

    private OrderType parseType(String name, String scheduledTime) {
        if (!name.equals("SCHEDULED") && !scheduledTime.isEmpty()) {
            throw new IllegalArgumentException("Unexpected scheduled delivery time");
        }
        return switch (name) {
            case "STANDARD" -> new StandardOrder();
            case "EXPRESS" -> new ExpressOrder();
            case "SCHEDULED" -> new ScheduledOrder(Instant.parse(scheduledTime));
            default -> throw new IllegalArgumentException("Unknown order type: " + name);
        };
    }

    private String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }
}
