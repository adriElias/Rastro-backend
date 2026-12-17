package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CoordinatesTest {

    @Test
    void acceptsBoundariesAndSixDecimalPlaces() {
        assertDoesNotThrow(() -> new Coordinates(new BigDecimal("-90.000000"), new BigDecimal("180.000000")));
    }

    @Test
    void rejectsNullOutOfRangeAndExcessPrecision() {
        assertThrows(IllegalArgumentException.class, () -> new Coordinates(null, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new Coordinates(new BigDecimal("90.01"), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new Coordinates(BigDecimal.ZERO, new BigDecimal("1.0000001")));
    }
}
