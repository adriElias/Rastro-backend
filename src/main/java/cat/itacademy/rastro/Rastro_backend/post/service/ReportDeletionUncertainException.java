package cat.itacademy.rastro.Rastro_backend.post.service;

public class ReportDeletionUncertainException extends RuntimeException {
    public ReportDeletionUncertainException(Throwable cause) {
        super("The report deletion outcome could not be confirmed", cause);
    }
}
