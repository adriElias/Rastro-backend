package cat.itacademy.rastro.Rastro_backend.post.service;

public class LostReportCreationUncertainException extends RuntimeException {

    public LostReportCreationUncertainException(Throwable cause) {
        super("The lost report creation outcome could not be confirmed", cause);
    }
}
