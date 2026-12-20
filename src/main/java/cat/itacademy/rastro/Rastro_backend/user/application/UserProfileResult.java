package cat.itacademy.rastro.Rastro_backend.user.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;

public record UserProfileResult(String name, String lastName, String email, String phoneNumber) {

    public static UserProfileResult from(User user) {
        return new UserProfileResult(
                user.name(),
                user.lastName(),
                user.email().value(),
                user.phoneNumber()
        );
    }
}
