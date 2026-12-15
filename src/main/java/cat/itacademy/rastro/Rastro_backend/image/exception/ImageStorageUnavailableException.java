package cat.itacademy.rastro.Rastro_backend.image.exception;

public class ImageStorageUnavailableException extends RuntimeException {

    public ImageStorageUnavailableException() {
        super("Image storage is unavailable");
    }

    public ImageStorageUnavailableException(Throwable cause) {
        super("Image storage is unavailable", cause);
    }
}
