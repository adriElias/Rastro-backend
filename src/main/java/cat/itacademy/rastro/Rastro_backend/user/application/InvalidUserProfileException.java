package cat.itacademy.rastro.Rastro_backend.user.application;

import java.util.List;

public class InvalidUserProfileException extends RuntimeException {

    private final List<ProfileFieldError> fieldErrors;

    public InvalidUserProfileException(List<ProfileFieldError> fieldErrors) {
        super("The profile request is invalid");
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public List<ProfileFieldError> fieldErrors() {
        return fieldErrors;
    }

    public record ProfileFieldError(String field, String message) {
    }
}
