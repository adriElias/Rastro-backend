package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;

import java.util.UUID;

public record AdminLockedAccount(UUID id, AccountStatus accountStatus) {
}
