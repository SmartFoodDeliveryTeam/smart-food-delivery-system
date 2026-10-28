package infrastructure.persistence;

import domain.policy.DeliveryPolicy;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Properties;
import java.util.stream.Collectors;

public final class FileDeliveryPolicy {
    private FileDeliveryPolicy() {
    }

    public static DeliveryPolicy load(Path file) {
        Properties values = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            values.load(reader);
            return new DeliveryPolicy(values.getProperty("deliveryZone"),
                    Arrays.stream(values.getProperty("restaurantIds", "").split(",", -1))
                            .map(String::trim).collect(Collectors.toSet()),
                    new BigDecimal(values.getProperty("minimumOrderValue", "")));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot load delivery policy: " + file.getFileName(), e);
        }
    }
}
