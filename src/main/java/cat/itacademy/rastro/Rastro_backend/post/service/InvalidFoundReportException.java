package cat.itacademy.rastro.Rastro_backend.post.service;

import java.util.Map;

public class InvalidFoundReportException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    public InvalidFoundReportException(Map<String, String> fieldErrors) {
        super("The found report request is invalid");
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> fieldErrors() { return fieldErrors; }
}
