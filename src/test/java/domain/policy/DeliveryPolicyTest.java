package domain.policy;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class DeliveryPolicyTest {
    final DeliveryPolicy policy = new DeliveryPolicy("Nablus", Set.of("R1"), new BigDecimal("20.00"));

    @Test
    void acceptsMinimumAndCaseInsensitiveZoneWithWhitespace() {
        assertDoesNotThrow(() -> policy.validate("R1", " nAbLuS ;Main Street;12", new BigDecimal("20.0")));
        assertDoesNotThrow(() -> policy.validate("R1", "Nablus;Main Street;12", new BigDecimal("20.01")));
    }

    @Test
    void rejectsBelowMinimumAndMissingTotalOrAddress() {
        assertThrows(IllegalArgumentException.class, () -> policy.validate("R1", "Nablus;Street;1", new BigDecimal("19.99")));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("R1", "Nablus;Street;1", null));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("R1", null, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("R4", "Nablus;Street;1", new BigDecimal("50")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Nablus", "Nablus;Street", ";Street;1", "Nablus;;1", "Nablus;Street;",
            "Nablus;Street;1;extra", "Nablus;Street\nname;1", "Nablus;Street;1\r", "Jenin;Street;1"})
    void rejectsInvalidOrOutsideAddresses(String address) {
        assertThrows(IllegalArgumentException.class, () -> policy.validate("R1", address, new BigDecimal("50")));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void rejectsMissingZone(String zone) {
        assertThrows(IllegalArgumentException.class, () -> new DeliveryPolicy(zone, Set.of("R1"), BigDecimal.ZERO));
    }

    @Test
    void rejectsInvalidConfigurationAndCopiesEligibleIds() {
        assertThrows(IllegalArgumentException.class, () -> new DeliveryPolicy("Nablus", null, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new DeliveryPolicy("Nablus", Set.of(), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new DeliveryPolicy("Nablus", Set.of(""), BigDecimal.ZERO));
        Set<String> withNull = new HashSet<>();
        withNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> new DeliveryPolicy("Nablus", withNull, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new DeliveryPolicy("Nablus", Set.of("R1"), null));
        assertThrows(IllegalArgumentException.class, () -> new DeliveryPolicy("Nablus", Set.of("R1"), BigDecimal.ONE.negate()));
        Set<String> ids = new HashSet<>(Set.of("R1"));
        DeliveryPolicy copied = new DeliveryPolicy("Nablus", ids, BigDecimal.ZERO);
        ids.clear();
        assertDoesNotThrow(() -> copied.validate("R1", "Nablus;Street;1", BigDecimal.ZERO));
    }
}
