package infrastructure.persistence;

import application.port.DriverRepository;
import application.port.OrderRepository;
import domain.model.*;
import domain.model.DriverStatus;
import domain.model.Order;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class FileDriverRepository implements DriverRepository {
    private final Path file;
    private final OrderRepository orders;

    public FileDriverRepository(Path file, OrderRepository orders) {
        this.file = file;
        this.orders = orders;
    }

    private DriverType parseType(String type, String range) {
        return switch (type) {
            case "BICYCLE" -> new BicycleDriver();
            case "MOTORCYCLE" -> new MotorcycleDriver();
            case "CAR" -> new CarDriver();
            case "ELECTRIC" -> new ElectricVehicleDriver(new BigDecimal(range));
            default -> throw new IllegalArgumentException("Unknown driver type: " + type);
        };
    }

    @Override
    public List<Driver> findAll() {
        try {
            List<Driver> drivers = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = line.split("\\|", -1);
                if (fields.length != 6 && fields.length != 8) {
                    throw new IllegalArgumentException("Expected six driver fields");
                }
                Driver driver = new Driver(fields[0], fields[1], DriverStatus.valueOf(fields[2]), fields[3],
                        new BigDecimal(fields[4]), Integer.parseInt(fields[5]), fields.length == 6 ? new CarDriver() : parseType(fields[6], fields[7]));
                if (!ids.add(driver.id())) {
                    throw new IllegalArgumentException("Duplicate driver ID: " + driver.id());
                }
                drivers.add(driver);
            }
            Set<String> busyIds = orders.findAll().stream().filter(Order::hasActiveDriverAssignment)
                    .map(Order::getDriverId).collect(Collectors.toSet());
            return drivers.stream().map(driver -> busyIds.contains(driver.id())
                    ? driver.withStatus(DriverStatus.BUSY) : driver).toList();
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot read drivers file: " + file, e);
        }
    }
}
