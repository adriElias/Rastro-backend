package cat.itacademy.rastro.Rastro_backend.image.service;

import cat.itacademy.rastro.Rastro_backend.image.exception.ImageTooLargeException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;
import cat.itacademy.rastro.Rastro_backend.image.exception.UnsupportedImageMediaTypeException;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImageValidatorTest {

    private final ImageValidator validator = new ImageValidator();

    @Test
    void shouldAcceptValidJpeg() throws IOException {
        ValidatedImage image = validator.validate(
                "pet.jpg", "image/jpeg", imageBytes("jpeg", 3, 2)
        );

        assertEquals(ImageFormat.JPEG, image.format());
        assertEquals("image/jpeg", image.format().mimeType());
        assertEquals(3, image.dimensions().width());
        assertEquals(2, image.dimensions().height());
        assertEquals(imageBytes("jpeg", 3, 2).length, image.size().bytes());
    }

    @Test
    void shouldAcceptValidPng() throws IOException {
        ValidatedImage image = validator.validate(
                "pet.png", "image/png", imageBytes("png", 2, 2)
        );

        assertEquals(ImageFormat.PNG, image.format());
        assertEquals(2, image.dimensions().width());
        assertEquals(2, image.dimensions().height());
    }

    @Test
    void shouldAcceptValidWebp() {
        byte[] webp = Base64.getMimeDecoder().decode(
                "UklGRlYAAABXRUJQVlA4IDoAAADwAgCdASoBAAEAAEcIhYWIhYSIAgICdaoD\n"
                        + "+AP6Ag1NGAD+/vNYf/5gZt2KO//mBv/80F4SW6//zLwASUNNVAgAAAB0ZXN0\n"
                        + "MXgxAA=="
        );

        ValidatedImage image = validator.validate("pet.webp", "image/webp", webp);

        assertEquals(ImageFormat.WEBP, image.format());
    }

    @Test
    void shouldAcceptExactlyFiveMebibytes() throws IOException {
        byte[] png = pngWithTextChunkOfExactLength(5 * 1024 * 1024);

        validator.validate("pet.png", "image/png", png);
    }

    @Test
    void shouldRejectMoreThanFiveMebibytes() throws IOException {
        byte[] png = imageBytes("png", 1, 1);
        byte[] padded = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(png, 0, padded, 0, png.length);

        assertThrows(ImageTooLargeException.class,
                () -> validator.validate("pet.png", "image/png", padded));
    }

    @Test
    void shouldRejectMismatchedMimeType() throws IOException {
        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.png", "image/jpeg", imageBytes("png", 1, 1)));
    }

    @Test
    void shouldRejectUnsupportedMimeTypeBeforeInspectingTheExtension() throws IOException {
        assertThrows(UnsupportedImageMediaTypeException.class,
                () -> validator.validate("pet.gif", "image/gif", imageBytes("png", 1, 1)));
    }

    @Test
    void shouldRejectTruncatedPngEvenWhenImageIoCanDecodeItsPixels() throws IOException {
        byte[] png = imageBytes("png", 4, 4);
        byte[] truncated = java.util.Arrays.copyOf(png, png.length - 12);

        assertNotNull(ImageIO.read(new ByteArrayInputStream(truncated)));
        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.png", "image/png", truncated));
    }

    @Test
    void shouldRejectTruncatedJpeg() throws IOException {
        byte[] jpeg = imageBytes("jpeg", 4, 4);
        byte[] truncated = java.util.Arrays.copyOf(jpeg, jpeg.length - 2);

        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.jpg", "image/jpeg", truncated));
    }

    @Test
    void shouldRejectCorruptJpegWithValidStartAndEndMarkers() throws IOException {
        byte[] jpeg = imageBytes("jpeg", 4, 4);
        byte[] corrupt = jpeg.clone();
        corrupt[2] = 0;

        assertEquals(0xff, corrupt[0] & 0xff);
        assertEquals(0xd8, corrupt[1] & 0xff);
        assertEquals(0xff, corrupt[corrupt.length - 2] & 0xff);
        assertEquals(0xd9, corrupt[corrupt.length - 1] & 0xff);
        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.jpg", "image/jpeg", corrupt));
    }

    @Test
    void shouldRejectCorruptPngCrc() throws IOException {
        byte[] png = imageBytes("png", 2, 2);
        byte[] corrupt = png.clone();
        corrupt[corrupt.length - 5] ^= 0x7f;

        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.png", "image/png", corrupt));
    }

    @Test
    void shouldRejectValidSignatureWithCorruptPayload() {
        byte[] corrupt = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 0};

        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.png", "image/png", corrupt));
    }

    @Test
    void shouldRejectTruncatedWebpWithValidContainerSignature() {
        byte[] webp = webpBytes();
        byte[] truncated = java.util.Arrays.copyOf(webp, webp.length - 1);

        assertEquals('R', truncated[0]);
        assertEquals('W', truncated[8]);
        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.webp", "image/webp", truncated));
    }

    @Test
    void shouldRejectCorruptWebpPayloadWithValidRiffLength() {
        byte[] corrupt = webpBytes();
        corrupt[20] ^= 0x7f;

        assertEquals('R', corrupt[0]);
        assertEquals('W', corrupt[8]);
        assertThrows(InvalidImageException.class,
                () -> validator.validate("pet.webp", "image/webp", corrupt));
    }

    private byte[] webpBytes() {
        return Base64.getMimeDecoder().decode(
                "UklGRlYAAABXRUJQVlA4IDoAAADwAgCdASoBAAEAAEcIhYWIhYSIAgICdaoD\n"
                        + "+AP6Ag1NGAD+/vNYf/5gZt2KO//mBv/80F4SW6//zLwASUNNVAgAAAB0ZXN0\n"
                        + "MXgxAA=="
        );
    }

    private byte[] imageBytes(String format, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, format, output);
        return output.toByteArray();
    }

    private byte[] pngWithTextChunkOfExactLength(int totalLength) throws IOException {
        byte[] original = imageBytes("png", 1, 1);
        int textDataLength = totalLength - original.length - 12;
        byte[] type = {'t', 'E', 'X', 't'};
        byte[] data = new byte[textDataLength];
        data[0] = 'k';
        data[1] = 0;
        CRC32 crc = new CRC32();
        crc.update(type);
        crc.update(data);

        ByteArrayOutputStream output = new ByteArrayOutputStream(totalLength);
        output.write(original, 0, original.length - 12);
        output.write(new byte[]{
                (byte) (textDataLength >>> 24), (byte) (textDataLength >>> 16),
                (byte) (textDataLength >>> 8), (byte) textDataLength
        });
        output.write(type);
        output.write(data);
        long value = crc.getValue();
        output.write(new byte[]{(byte) (value >>> 24), (byte) (value >>> 16),
                (byte) (value >>> 8), (byte) value});
        output.write(original, original.length - 12, 12);
        return output.toByteArray();
    }
}
