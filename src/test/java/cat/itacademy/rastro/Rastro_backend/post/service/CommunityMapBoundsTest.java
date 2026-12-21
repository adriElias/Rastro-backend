package cat.itacademy.rastro.Rastro_backend.post.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CommunityMapBoundsTest {
    @Test
    void parsesValidNonWrappingBoundsWithoutChangingTheirValues() {
        CommunityMapBounds bounds = CommunityMapBounds.parse("-2.125", "41.2", "-0.125", "42.2");

        assertEquals(new BigDecimal("-2.125"), bounds.west());
        assertEquals(new BigDecimal("41.2"), bounds.south());
        assertEquals(new BigDecimal("-0.125"), bounds.east());
        assertEquals(new BigDecimal("42.2"), bounds.north());
    }

    @Test
    void rejectsMissingMalformedReversedEqualAndOutOfRangeBounds() {
        assertThrows(InvalidCommunityMapRequestException.class, () -> CommunityMapBounds.parse(null, "1", "2", "3"));
        assertThrows(InvalidCommunityMapRequestException.class, () -> CommunityMapBounds.parse("NaN", "1", "2", "3"));
        assertThrows(InvalidCommunityMapRequestException.class, () -> CommunityMapBounds.parse("3", "1", "2", "3"));
        assertThrows(InvalidCommunityMapRequestException.class, () -> CommunityMapBounds.parse("1", "3", "2", "3"));
        assertThrows(InvalidCommunityMapRequestException.class, () -> CommunityMapBounds.parse("-181", "1", "2", "3"));
        assertThrows(InvalidCommunityMapRequestException.class, () -> CommunityMapBounds.parse("1", "-91", "2", "3"));
    }

    @Test
    void rejectsSpansGreaterThanTwoDegreesButAcceptsExactlyTwo() {
        CommunityMapBounds.parse("1", "1", "3", "3");

        assertThrows(InvalidCommunityMapRequestException.class,
                () -> CommunityMapBounds.parse("1", "1", "3.0001", "3"));
        assertThrows(InvalidCommunityMapRequestException.class,
                () -> CommunityMapBounds.parse("1", "1", "3", "3.0001"));
    }
}
