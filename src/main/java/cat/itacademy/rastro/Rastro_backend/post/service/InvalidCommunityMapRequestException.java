package cat.itacademy.rastro.Rastro_backend.post.service;

import java.util.Map;

public class InvalidCommunityMapRequestException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    public InvalidCommunityMapRequestException(Map<String, String> fieldErrors) {
        super("The community map request is invalid");
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
