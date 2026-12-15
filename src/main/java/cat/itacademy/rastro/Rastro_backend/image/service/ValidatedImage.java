package cat.itacademy.rastro.Rastro_backend.image.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageDimensions;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageSize;

import java.util.Objects;

/**
 * Immutable data produced after an image passes ImageValidator.
 * Its package-private constructor is accessible to every class in this package, not only ImageValidator.
 */
public final class ValidatedImage {

    private final ImageFormat format;
    private final ImageSize size;
    private final ImageDimensions dimensions;
    private final byte[] bytes;

    ValidatedImage(ImageFormat format, ImageSize size, ImageDimensions dimensions, byte[] bytes) {
        this.format = Objects.requireNonNull(format, "format");
        this.size = Objects.requireNonNull(size, "size");
        this.dimensions = Objects.requireNonNull(dimensions, "dimensions");
        Objects.requireNonNull(bytes, "bytes");
        if (size.bytes() != bytes.length) {
            throw new IllegalArgumentException("Image size must match the byte array length");
        }
        this.bytes = bytes.clone();
    }

    public ImageFormat format() {
        return format;
    }

    public ImageSize size() {
        return size;
    }

    public ImageDimensions dimensions() {
        return dimensions;
    }

    public byte[] bytes() {
        return bytes.clone();
    }

}
