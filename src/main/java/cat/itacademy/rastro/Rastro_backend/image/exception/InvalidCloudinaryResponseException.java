package cat.itacademy.rastro.Rastro_backend.image.exception;

public class InvalidCloudinaryResponseException extends RuntimeException {

    public InvalidCloudinaryResponseException() {
        super("Cloudinary returned an invalid image response");
    }
}
