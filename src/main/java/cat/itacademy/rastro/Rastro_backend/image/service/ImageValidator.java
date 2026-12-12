package cat.itacademy.rastro.Rastro_backend.image.service;

import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;
import cat.itacademy.rastro.Rastro_backend.image.exception.UnsupportedImageMediaTypeException;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageDimensions;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageSize;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.event.IIOReadWarningListener;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.zip.CRC32;

@Component
public class ImageValidator {

    public ValidatedImage validate(String filename, String contentType, byte[] bytes) {
        if (bytes == null || filename == null || filename.isBlank()) {
            throw new InvalidImageException();
        }
        ImageSize imageSize = new ImageSize(bytes.length);

        ImageFormat mimeFormat = ImageFormat.fromMimeType(contentType)
                .orElseThrow(UnsupportedImageMediaTypeException::new);
        ImageFormat extensionFormat = ImageFormat.fromExtension(extension(filename))
                .orElseThrow(InvalidImageException::new);
        if (mimeFormat != extensionFormat) {
            throw new InvalidImageException();
        }

        validateContainer(extensionFormat, bytes);
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw new InvalidImageException();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new InvalidImageException();
            }
            ImageReader reader = readers.next();
            try {
                boolean[] warningReceived = {false};
                IIOReadWarningListener warningListener = (source, warning) -> warningReceived[0] = true;
                reader.addIIOReadWarningListener(warningListener);
                reader.setInput(input, false, true);
                if (!extensionFormat.matchesReaderFormat(reader.getFormatName())) {
                    throw new InvalidImageException();
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                ImageDimensions dimensions = new ImageDimensions(width, height);

                BufferedImage decoded = reader.read(0);
                if (decoded == null || warningReceived[0]
                        || decoded.getWidth() != width || decoded.getHeight() != height) {
                    throw new InvalidImageException();
                }
                return new ValidatedImage(extensionFormat, imageSize, dimensions, bytes);
            } finally {
                reader.dispose();
            }
        } catch (IOException | ArithmeticException exception) {
            throw new InvalidImageException(exception);
        }
    }

    private String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1);
    }

    private void validateContainer(ImageFormat format, byte[] bytes) {
        switch (format) {
            case JPEG -> {
                if (bytes.length < 4 || unsigned(bytes[0]) != 0xff || unsigned(bytes[1]) != 0xd8
                        || unsigned(bytes[bytes.length - 2]) != 0xff
                        || unsigned(bytes[bytes.length - 1]) != 0xd9) {
                    throw new InvalidImageException();
                }
            }
            case PNG -> validatePng(bytes);
            case WEBP -> validateWebp(bytes);
        }
    }

    private void validatePng(byte[] bytes) {
        byte[] signature = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
        if (bytes.length < 20) {
            throw new InvalidImageException();
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != signature[i]) {
                throw new InvalidImageException();
            }
        }

        int offset = 8;
        boolean headerSeen = false;
        boolean endSeen = false;
        while (offset <= bytes.length - 12) {
            long length = readUnsignedInt(bytes, offset);
            if (length > bytes.length - offset - 12L) {
                throw new InvalidImageException();
            }
            int chunkLength = (int) length;
            String type = new String(bytes, offset + 4, 4, java.nio.charset.StandardCharsets.US_ASCII);
            CRC32 crc = new CRC32();
            crc.update(bytes, offset + 4, chunkLength + 4);
            long expectedCrc = readUnsignedInt(bytes, offset + 8 + chunkLength);
            if (crc.getValue() != expectedCrc) {
                throw new InvalidImageException();
            }
            if (!headerSeen && !"IHDR".equals(type)) {
                throw new InvalidImageException();
            }
            headerSeen |= "IHDR".equals(type);
            offset += chunkLength + 12;
            if ("IEND".equals(type)) {
                if (chunkLength != 0 || offset != bytes.length) {
                    throw new InvalidImageException();
                }
                endSeen = true;
                break;
            }
        }
        if (!headerSeen || !endSeen) {
            throw new InvalidImageException();
        }
    }

    private void validateWebp(byte[] bytes) {
        if (bytes.length < 12 || bytes[0] != 'R' || bytes[1] != 'I' || bytes[2] != 'F' || bytes[3] != 'F'
                || bytes[8] != 'W' || bytes[9] != 'E' || bytes[10] != 'B' || bytes[11] != 'P'
                || readLittleEndianUnsignedInt(bytes, 4) != bytes.length - 8L) {
            throw new InvalidImageException();
        }
    }

    private long readUnsignedInt(byte[] bytes, int offset) {
        return ((long) unsigned(bytes[offset]) << 24)
                | ((long) unsigned(bytes[offset + 1]) << 16)
                | ((long) unsigned(bytes[offset + 2]) << 8)
                | unsigned(bytes[offset + 3]);
    }

    private long readLittleEndianUnsignedInt(byte[] bytes, int offset) {
        return (long) unsigned(bytes[offset])
                | ((long) unsigned(bytes[offset + 1]) << 8)
                | ((long) unsigned(bytes[offset + 2]) << 16)
                | ((long) unsigned(bytes[offset + 3]) << 24);
    }

    private int unsigned(byte value) {
        return value & 0xff;
    }
}
