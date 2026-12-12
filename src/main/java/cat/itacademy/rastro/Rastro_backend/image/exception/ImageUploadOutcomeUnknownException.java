package cat.itacademy.rastro.Rastro_backend.image.exception;

public class ImageUploadOutcomeUnknownException extends RuntimeException {

    public ImageUploadOutcomeUnknownException(Throwable cause) {
        super("The Cloudinary upload outcome could not be determined", cause);
    }
}
