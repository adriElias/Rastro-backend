package cat.itacademy.rastro.Rastro_backend.post.service;

public class FoundReportCreationUncertainException extends RuntimeException {
    public FoundReportCreationUncertainException(Throwable cause) {
        super("The found report creation outcome could not be confirmed", cause);
    }
}
