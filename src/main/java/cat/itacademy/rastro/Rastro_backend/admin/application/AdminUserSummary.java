package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;

import java.time.Instant;
import java.util.UUID;

public record AdminUserSummary(
        UUID id,
        String name,
        String lastName,
        String email,
        UserRole role,
        AccountStatus accountStatus,
        Instant registrationDate
) {
}
