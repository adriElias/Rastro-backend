package cat.itacademy.rastro.Rastro_backend.post.service;

import java.util.Map;

public class ReportPaginationException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    public ReportPaginationException(String field, String message) {
        super("Invalid report pagination parameters");
        this.fieldErrors = Map.of(field, message);
    }

    public Map<String, String> fieldErrors() { return fieldErrors; }
}
