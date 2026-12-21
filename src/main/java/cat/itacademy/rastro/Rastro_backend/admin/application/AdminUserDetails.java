package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;

import java.time.Instant;
import java.util.UUID;

public record AdminUserDetails(
        UUID id,
        String name,
        String lastName,
        String email,
        String phoneNumber,
        UserRole role,
        AccountStatus accountStatus,
        Instant registrationDate
) {
    static AdminUserDetails from(User user) {
        return new AdminUserDetails(user.id().value(), user.name(), user.lastName(), user.email().value(),
                user.phoneNumber(), user.role(), user.accountStatus(), user.registrationDate());
    }
}
