package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApproximateAgeTest {
    @Test
    void acceptsPositiveAgeAndKnownUnit() {
        assertDoesNotThrow(() -> new ApproximateAge(3, AgeUnit.MONTHS));
    }

    @Test
    void rejectsMissingOrInvalidPair() {
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(null, null));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(3, null));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(null, AgeUnit.YEARS));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(0, AgeUnit.YEARS));
    }
}
