package cat.itacademy.rastro.Rastro_backend.image.exception;

public class InvalidImageException extends RuntimeException {

    public InvalidImageException() {
        super("The uploaded image is invalid");
    }

    public InvalidImageException(Throwable cause) {
        super("The uploaded image is invalid", cause);
    }
}
