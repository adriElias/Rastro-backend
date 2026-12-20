package cat.itacademy.rastro.Rastro_backend.user.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;

import java.util.List;

public class UpdateUserProfileUseCase {

    private final UserProfilePort userProfilePort;

    public UpdateUserProfileUseCase(
            UserProfilePort userProfilePort
    ) {
        this.userProfilePort = userProfilePort;
    }

    public UserProfileResult update(UserId userId, UpdateUserProfileCommand command) {
        User current = userProfilePort.findById(userId)
                .orElseThrow(UserProfileNotFoundException::new);
        String phoneNumber = command.phoneNumberProvided()
                ? command.phoneNumber()
                : current.phoneNumber();

        User updated;
        try {
            updated = new User(
                    current.id(),
                    command.name(),
                    command.lastName(),
                    current.email(),
                    current.passwordHash(),
                    phoneNumber,
                    current.registrationDate(),
                    current.role(),
                    current.accountStatus()
            );
        } catch (IllegalArgumentException exception) {
            throw validationException(exception);
        }

        userProfilePort.update(updated);
        return UserProfileResult.from(updated);
    }

    private InvalidUserProfileException validationException(IllegalArgumentException exception) {
        String message = exception.getMessage() == null ? "Invalid value" : exception.getMessage();
        String field = message.startsWith("Last name") ? "lastName"
                : message.startsWith("Phone number") ? "phoneNumber" : "name";
        return new InvalidUserProfileException(List.of(
                new InvalidUserProfileException.ProfileFieldError(field, message)
        ));
    }
}
