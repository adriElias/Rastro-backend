package cat.itacademy.rastro.Rastro_backend.user.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

interface UserJpaRepository extends JpaRepository<UserJpaEntity, UUID> {

    Optional<UserJpaEntity> findByEmail(String email);

    @Query("select user.accountStatus from UserJpaEntity user where user.id = :userId")
    Optional<AccountStatus> findAccountStatusById(@Param("userId") UUID userId);
}
