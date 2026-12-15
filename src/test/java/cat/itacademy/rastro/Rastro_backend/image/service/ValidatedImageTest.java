package cat.itacademy.rastro.Rastro_backend.image.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageDimensions;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageSize;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ValidatedImageTest {

    @Test
    void shouldRejectBytesThatDoNotMatchDeclaredSize() {
        assertThrows(IllegalArgumentException.class, () -> new ValidatedImage(
                ImageFormat.PNG, new ImageSize(2), new ImageDimensions(1, 1), new byte[]{1}
        ));
    }

    @Test
    void shouldDefensivelyCopyBytesOnConstructionAndAccess() {
        byte[] source = {1, 2, 3};
        ValidatedImage image = new ValidatedImage(
                ImageFormat.PNG, new ImageSize(source.length), new ImageDimensions(1, 1), source
        );

        source[0] = 9;
        assertArrayEquals(new byte[]{1, 2, 3}, image.bytes());

        byte[] exposed = image.bytes();
        exposed[1] = 9;
        assertArrayEquals(new byte[]{1, 2, 3}, image.bytes());
    }

    @Test
    void shouldRetainValidatedValueObjects() {
        ValidatedImage image = new ValidatedImage(
                ImageFormat.WEBP, new ImageSize(4), new ImageDimensions(2, 2), new byte[]{1, 2, 3, 4}
        );

        assertEquals(ImageFormat.WEBP, image.format());
        assertEquals(new ImageSize(4), image.size());
        assertEquals(new ImageDimensions(2, 2), image.dimensions());
    }

}
