package cat.itacademy.rastro.Rastro_backend.user.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;

import java.util.Optional;
import java.util.UUID;

public interface UserAccountStatusLookupPort {

    Optional<AccountStatus> findAccountStatus(UUID userId);
}
