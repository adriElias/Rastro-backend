package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;

public record ImageDimensions(int width, int height) {

    public static final int MAX_DIMENSION = 8192;
    public static final long MAX_PIXELS = 25_000_000L;

    public ImageDimensions {
        if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION
                || Math.multiplyExact((long) width, (long) height) > MAX_PIXELS) {
            throw new InvalidImageException();
        }
    }

    public long pixelCount() {
        return Math.multiplyExact((long) width, (long) height);
    }
}
