package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SearchRadiusTest {
    @Test
    void acceptsPositiveValueAtMaximumWithTwoDecimals() {
        assertDoesNotThrow(() -> new SearchRadius(new BigDecimal("50.00")));
    }

    @Test
    void rejectsNullNonPositiveOverMaximumAndExcessPrecision() {
        assertThrows(IllegalArgumentException.class, () -> new SearchRadius(null));
        assertThrows(IllegalArgumentException.class, () -> new SearchRadius(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new SearchRadius(new BigDecimal("50.01")));
        assertThrows(IllegalArgumentException.class, () -> new SearchRadius(new BigDecimal("1.001")));
    }
}
