package cat.itacademy.rastro.Rastro_backend.post.service;

public class LostReportUpdateUncertainException extends RuntimeException {
    public LostReportUpdateUncertainException(Throwable cause) {
        super("The lost report update outcome could not be confirmed", cause);
    }
}
