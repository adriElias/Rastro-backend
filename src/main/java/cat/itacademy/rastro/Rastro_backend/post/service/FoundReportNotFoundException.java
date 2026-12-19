package cat.itacademy.rastro.Rastro_backend.post.service;

public class FoundReportNotFoundException extends RuntimeException {
    public FoundReportNotFoundException() { super("The found report was not found"); }
}
