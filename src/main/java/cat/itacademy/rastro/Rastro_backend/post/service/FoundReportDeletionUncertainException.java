package cat.itacademy.rastro.Rastro_backend.post.service;

public class FoundReportDeletionUncertainException extends RuntimeException {
    public FoundReportDeletionUncertainException(Throwable cause) {
        super("The found report deletion outcome could not be confirmed", cause);
    }
}
