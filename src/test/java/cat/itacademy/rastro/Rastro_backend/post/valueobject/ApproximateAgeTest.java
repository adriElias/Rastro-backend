package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApproximateAgeTest {
    @Test
    void acceptsPositiveAgeAndKnownUnit() {
        assertDoesNotThrow(() -> new ApproximateAge(3, AgeUnit.MONTHS));
    }

    @Test
    void acceptsInclusiveUnitSpecificBoundaries() {
        assertDoesNotThrow(() -> new ApproximateAge(1, AgeUnit.YEARS));
        assertDoesNotThrow(() -> new ApproximateAge(39, AgeUnit.YEARS));
        assertDoesNotThrow(() -> new ApproximateAge(40, AgeUnit.YEARS));
        assertDoesNotThrow(() -> new ApproximateAge(1, AgeUnit.MONTHS));
        assertDoesNotThrow(() -> new ApproximateAge(479, AgeUnit.MONTHS));
        assertDoesNotThrow(() -> new ApproximateAge(480, AgeUnit.MONTHS));
        assertEquals(Map.of(), ApproximateAge.validationErrors(null, null));
    }

    @Test
    void reportsExactUnitSpecificErrorsForOutOfRangeAges() {
        assertEquals("Age must be a whole number between 1 and 40 years.",
                ApproximateAge.validationErrors(0, AgeUnit.YEARS).get("approxAge"));
        assertEquals("Age must be a whole number between 1 and 40 years.",
                ApproximateAge.validationErrors(41, AgeUnit.YEARS).get("approxAge"));
        assertEquals("Age must be a whole number between 1 and 480 months.",
                ApproximateAge.validationErrors(0, AgeUnit.MONTHS).get("approxAge"));
        assertEquals("Age must be a whole number between 1 and 480 months.",
                ApproximateAge.validationErrors(481, AgeUnit.MONTHS).get("approxAge"));
        assertEquals("Age must be a whole number between 1 and 40 years.",
                ApproximateAge.validationErrors(-1, AgeUnit.YEARS).get("approxAge"));
        assertEquals("Age must be a whole number between 1 and 480 months.",
                ApproximateAge.validationErrors(-1, AgeUnit.MONTHS).get("approxAge"));
        assertEquals("Age must be a whole number between 1 and 40 years.",
                ApproximateAge.validationErrors(Integer.MAX_VALUE, AgeUnit.YEARS).get("approxAge"));
    }

    @Test
    void rejectsMissingOrInvalidPair() {
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(null, null));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(3, null));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(null, AgeUnit.YEARS));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(0, AgeUnit.YEARS));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(-1, AgeUnit.MONTHS));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(41, AgeUnit.YEARS));
        assertThrows(IllegalArgumentException.class, () -> new ApproximateAge(481, AgeUnit.MONTHS));
    }
}
