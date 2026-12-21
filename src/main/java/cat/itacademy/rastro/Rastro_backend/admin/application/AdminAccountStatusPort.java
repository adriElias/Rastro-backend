package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdminAccountStatusPort {

    List<AdminLockedAccount> lockAdministratorsInIdOrder();

    Optional<AdminAccountStatusTarget> findTarget(UUID userId);

    void updateStatus(UUID userId, AccountStatus accountStatus);
}
