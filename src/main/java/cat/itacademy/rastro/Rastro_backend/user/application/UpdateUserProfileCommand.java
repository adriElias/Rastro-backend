package cat.itacademy.rastro.Rastro_backend.user.application;

public record UpdateUserProfileCommand(
        String name,
        String lastName,
        String phoneNumber,
        boolean phoneNumberProvided
) {
}
