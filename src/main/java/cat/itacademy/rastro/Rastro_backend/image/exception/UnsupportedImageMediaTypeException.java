package cat.itacademy.rastro.Rastro_backend.image.exception;

public class UnsupportedImageMediaTypeException extends RuntimeException {

    public UnsupportedImageMediaTypeException() {
        super("The uploaded image media type is not supported");
    }
}
