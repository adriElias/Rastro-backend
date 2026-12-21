package cat.itacademy.rastro.Rastro_backend.admin.application;

public record AdminProfileUpdate(
        String name,
        boolean nameProvided,
        String lastName,
        boolean lastNameProvided,
        String phoneNumber,
        boolean phoneNumberProvided
) {
}
