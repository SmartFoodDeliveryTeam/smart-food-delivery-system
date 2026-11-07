package domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderAndDriverTypesTest {
    private Order order(String distance, int quantity, OrderType type) {
        return new Order("O1", "customer", "R1", "Nablus;Street;1",
                List.of(new OrderItem("M1", "Meal", BigDecimal.TEN, quantity)), OrderStatus.PENDING,
                null, null, PaymentStatus.UNPAID, new BigDecimal(distance), type);
    }

    @Test
    void orderTypesKeepTheirRulesAcrossLifecycleCopies() {
        Instant now = Instant.parse("2026-11-07T10:00:00Z");
        OrderType[] types = {new StandardOrder(), new ExpressOrder(), new ScheduledOrder(now.plusSeconds(3600))};
        for (OrderType type : types) {
            type.validate(now);
            Order pending = order("3", 2, type);
            Bill bill = new Bill(new BigDecimal("20"), new BigDecimal("6").add(type.additionalFee()), BigDecimal.ZERO, "NORMAL");
            Order delivered = pending.withBill(bill, new BigDecimal("3")).markPaid().confirm().startPreparation()
                    .markReady().assignDriver("D1").sendOutForDelivery().markDelivered();
            assertEquals(type, delivered.getType());
            assertEquals(2, delivered.getItemCount());
            assertEquals(bill, delivered.getBill());
            assertEquals(PaymentStatus.PAID, delivered.getPaymentStatus());
        }
        assertEquals("STANDARD", types[0].name());
        assertEquals("EXPRESS", types[1].name());
        assertEquals("SCHEDULED", types[2].name());
        assertNull(types[0].scheduledTime());
        assertEquals(now.plusSeconds(3600), types[2].scheduledTime());
        assertThrows(IllegalArgumentException.class, () -> new ScheduledOrder(null));
        assertThrows(IllegalArgumentException.class, () -> new ScheduledOrder(now).validate(now));
        assertThrows(IllegalArgumentException.class, () -> new ScheduledOrder(now.minusSeconds(1)).validate(now));
    }

    @Test
    void driversRespectDistanceAndCapacityAtBoundaries() {
        DriverType[] types = {new BicycleDriver(), new MotorcycleDriver(), new CarDriver(),
                new ElectricVehicleDriver(new BigDecimal("40"))};
        String[] distances = {"5", "20", "100", "40"};
        int[] capacities = {10, 30, 200, 200};
        String[] names = {"BICYCLE", "MOTORCYCLE", "CAR", "ELECTRIC"};
        for (int i = 0; i < types.length; i++) {
            DriverType type = types[i];
            assertEquals(names[i], type.name());
            assertTrue(type.supports(order(distances[i], capacities[i], new StandardOrder())));
            assertFalse(type.supports(order(new BigDecimal(distances[i]).add(new BigDecimal("0.01")).toPlainString(), 1, new StandardOrder())));
            assertFalse(type.supports(order("0", capacities[i] + 1, new StandardOrder())));
            Driver driver = new Driver("D1", "Driver", DriverStatus.AVAILABLE, "R1", BigDecimal.ZERO, 0, type);
            assertEquals(type, driver.withStatus(DriverStatus.BUSY).type());
        }
        assertTrue(new ElectricVehicleDriver(BigDecimal.ZERO).supports(order("0", 1, new StandardOrder())));
        assertThrows(IllegalArgumentException.class, () -> new ElectricVehicleDriver(null));
        assertThrows(IllegalArgumentException.class, () -> new ElectricVehicleDriver(BigDecimal.ONE.negate()));
        assertThrows(IllegalArgumentException.class, () -> new Driver("D1", "Driver", DriverStatus.AVAILABLE,
                "R1", BigDecimal.ZERO, 0, null));
    }
}
