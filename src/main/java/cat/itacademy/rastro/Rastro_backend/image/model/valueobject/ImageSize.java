package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import cat.itacademy.rastro.Rastro_backend.image.exception.ImageTooLargeException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;

public record ImageSize(int bytes) {

    public static final int MAX_BYTES = 5 * 1024 * 1024;

    public ImageSize {
        if (bytes < 1) {
            throw new InvalidImageException();
        }
        if (bytes > MAX_BYTES) {
            throw new ImageTooLargeException();
        }
    }
}
