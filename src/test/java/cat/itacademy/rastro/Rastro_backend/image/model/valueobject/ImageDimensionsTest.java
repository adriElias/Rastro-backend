package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageDimensionsTest {

    @Test
    void shouldAcceptPositiveDimensionsAtThePixelLimit() {
        ImageDimensions dimensions = new ImageDimensions(5000, 5000);

        assertEquals(25_000_000L, dimensions.pixelCount());
    }

    @Test
    void shouldRejectDimensionsAboveThePixelLimit() {
        assertThrows(InvalidImageException.class, () -> new ImageDimensions(5001, 5000));
    }

    @Test
    void shouldRejectZeroNegativeAndOversizedIndividualDimensions() {
        assertThrows(InvalidImageException.class, () -> new ImageDimensions(0, 1));
        assertThrows(InvalidImageException.class, () -> new ImageDimensions(1, -1));
        assertThrows(InvalidImageException.class, () -> new ImageDimensions(8193, 1));
        assertThrows(InvalidImageException.class, () -> new ImageDimensions(1, 8193));
    }

    @Test
    void shouldHaveValueBasedEquality() {
        assertEquals(new ImageDimensions(400, 300), new ImageDimensions(400, 300));
    }
}
