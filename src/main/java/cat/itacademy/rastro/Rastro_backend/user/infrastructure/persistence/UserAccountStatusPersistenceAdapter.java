package cat.itacademy.rastro.Rastro_backend.user.infrastructure.persistence;

import cat.itacademy.rastro.Rastro_backend.user.application.UserAccountStatusLookupPort;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class UserAccountStatusPersistenceAdapter implements UserAccountStatusLookupPort {

    private final UserJpaRepository repository;

    public UserAccountStatusPersistenceAdapter(UserJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<AccountStatus> findAccountStatus(UUID userId) {
        return repository.findAccountStatusById(userId);
    }
}
