package cat.itacademy.rastro.Rastro_backend.admin.application;

public class AdminUserConflictException extends RuntimeException {

    private final String code;

    public AdminUserConflictException(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
