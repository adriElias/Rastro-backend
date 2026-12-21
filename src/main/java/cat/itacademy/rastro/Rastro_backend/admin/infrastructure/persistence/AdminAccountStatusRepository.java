package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.persistence;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAccountStatusPort;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAccountStatusTarget;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminLockedAccount;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AdminAccountStatusRepository implements AdminAccountStatusPort {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public AdminAccountStatusRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<AdminLockedAccount> lockAdministratorsInIdOrder() {
        return jdbcTemplate.query("""
                        select id, account_status::text as account_status
                        from app_user
                        where role = 'ADMIN'::user_role_enum
                        order by id
                        for update
                        """, new MapSqlParameterSource(), (resultSet, rowNumber) -> new AdminLockedAccount(
                        resultSet.getObject("id", UUID.class),
                        AccountStatus.valueOf(resultSet.getString("account_status"))
                ));
    }

    @Override
    public Optional<AdminAccountStatusTarget> findTarget(UUID userId) {
        List<AdminAccountStatusTarget> result = jdbcTemplate.query("""
                        select role::text as role, account_status::text as account_status
                        from app_user where id = :id
                        """, new MapSqlParameterSource("id", userId), (rs, row) -> new AdminAccountStatusTarget(
                        UserRole.valueOf(rs.getString("role")), AccountStatus.valueOf(rs.getString("account_status"))
                ));
        return result.stream().findFirst();
    }

    @Override
    public void updateStatus(UUID userId, AccountStatus accountStatus) {
        jdbcTemplate.update("update app_user set account_status = cast(:status as account_status_enum) where id = :id",
                new MapSqlParameterSource().addValue("status", accountStatus.name()).addValue("id", userId));
    }
}
