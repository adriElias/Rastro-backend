package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageFormatTest {

    @Test
    void shouldResolveSupportedExtensionsCaseInsensitively() {
        assertEquals(Optional.of(ImageFormat.JPEG), ImageFormat.fromExtension("jpg"));
        assertEquals(Optional.of(ImageFormat.JPEG), ImageFormat.fromExtension("JPEG"));
        assertEquals(Optional.of(ImageFormat.PNG), ImageFormat.fromExtension("Png"));
        assertEquals(Optional.of(ImageFormat.WEBP), ImageFormat.fromExtension("webp"));
        assertEquals(Optional.empty(), ImageFormat.fromExtension("gif"));
    }

    @Test
    void shouldResolveMimeTypesCaseInsensitively() {
        assertEquals(Optional.of(ImageFormat.JPEG), ImageFormat.fromMimeType("IMAGE/JPEG"));
        assertEquals(Optional.of(ImageFormat.PNG), ImageFormat.fromMimeType("image/png"));
        assertEquals(Optional.of(ImageFormat.WEBP), ImageFormat.fromMimeType("image/webp"));
        assertEquals(Optional.empty(), ImageFormat.fromMimeType("image/gif"));
    }

    @Test
    void shouldExposeMimeTypeAndReaderAliasesForEachFormat() {
        assertEquals("image/jpeg", ImageFormat.JPEG.mimeType());
        assertEquals("jpg", ImageFormat.JPEG.canonicalExtension());
        assertTrue(ImageFormat.JPEG.matchesReaderFormat("JPEG"));
        assertTrue(ImageFormat.JPEG.matchesReaderFormat("JPG"));
        assertFalse(ImageFormat.JPEG.matchesReaderFormat("PNG"));
        assertEquals("image/png", ImageFormat.PNG.mimeType());
        assertEquals("png", ImageFormat.PNG.canonicalExtension());
        assertTrue(ImageFormat.PNG.matchesReaderFormat("PNG"));
        assertEquals("image/webp", ImageFormat.WEBP.mimeType());
        assertEquals("webp", ImageFormat.WEBP.canonicalExtension());
        assertTrue(ImageFormat.WEBP.matchesReaderFormat("WebP"));
    }
}
