package cat.itacademy.rastro.Rastro_backend.post.service;

public class FoundReportUpdateUncertainException extends RuntimeException {
    public FoundReportUpdateUncertainException(Throwable cause) {
        super("The found report update outcome could not be confirmed", cause);
    }
}
