package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import cat.itacademy.rastro.Rastro_backend.image.exception.ImageTooLargeException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageSizeTest {

    @Test
    void shouldAcceptOneByteAndExactMaximum() {
        assertEquals(1, new ImageSize(1).bytes());
        assertEquals(5 * 1024 * 1024, new ImageSize(ImageSize.MAX_BYTES).bytes());
    }

    @Test
    void shouldRejectZeroAndNegativeSizesAsInvalidImages() {
        assertThrows(InvalidImageException.class, () -> new ImageSize(0));
        assertThrows(InvalidImageException.class, () -> new ImageSize(-1));
    }

    @Test
    void shouldRejectOneByteAboveMaximumAsTooLarge() {
        assertThrows(ImageTooLargeException.class, () -> new ImageSize(ImageSize.MAX_BYTES + 1));
    }

    @Test
    void shouldHaveValueBasedEquality() {
        assertEquals(new ImageSize(128), new ImageSize(128));
    }
}
