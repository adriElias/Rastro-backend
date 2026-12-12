package cat.itacademy.rastro.Rastro_backend.image.exception;

public class ImageTooLargeException extends RuntimeException {

    public ImageTooLargeException() {
        super("The uploaded image exceeds the maximum allowed size");
    }
}
