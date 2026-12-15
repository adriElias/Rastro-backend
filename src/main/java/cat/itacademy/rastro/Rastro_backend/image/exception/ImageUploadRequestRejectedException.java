package cat.itacademy.rastro.Rastro_backend.image.exception;

/** An SDK request rejected locally before an upload could be sent. */
public class ImageUploadRequestRejectedException extends RuntimeException {

    public ImageUploadRequestRejectedException(Throwable cause) {
        super("The image upload request was rejected before transmission", cause);
    }
}
