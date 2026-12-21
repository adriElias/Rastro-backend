package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;

import java.util.UUID;

public record AdminAccountStatusResult(UUID id, AccountStatus accountStatus, boolean changed) {
}
