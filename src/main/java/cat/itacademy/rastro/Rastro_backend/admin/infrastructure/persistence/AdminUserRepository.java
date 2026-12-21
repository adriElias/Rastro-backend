package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.persistence;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserListingPort;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserPage;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserSummary;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class AdminUserRepository implements AdminUserListingPort {

    private static final String FILTERS = """
            where (cast(:search as text) is null
                or lower(user_account.name) like '%' || lower(:search) || '%'
                or lower(user_account.last_name) like '%' || lower(:search) || '%'
                or lower(user_account.email) like '%' || lower(:search) || '%')
              and (cast(:role as user_role_enum) is null or user_account.role = cast(:role as user_role_enum))
              and (cast(:accountStatus as account_status_enum) is null
                   or user_account.account_status = cast(:accountStatus as account_status_enum))
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public AdminUserRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public AdminUserPage findUsers(
            String search, UserRole role, AccountStatus accountStatus, int page, int size
    ) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("search", search)
                .addValue("role", role == null ? null : role.name())
                .addValue("accountStatus", accountStatus == null ? null : accountStatus.name());
        long total = jdbcTemplate.queryForObject("select count(*) from app_user user_account " + FILTERS,
                parameters, Long.class);
        parameters.addValue("limit", size).addValue("offset", (long) page * size);
        List<AdminUserSummary> content = jdbcTemplate.query("""
                        select user_account.id, user_account.name, user_account.last_name, user_account.email,
                               user_account.role::text as role, user_account.account_status::text as account_status,
                               user_account.registration_date
                        from app_user user_account
                        """ + FILTERS + """
                        order by user_account.registration_date desc, user_account.id desc
                        limit :limit offset :offset
                        """, parameters, (resultSet, rowNumber) -> new AdminUserSummary(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getString("name"),
                        resultSet.getString("last_name"),
                        resultSet.getString("email"),
                        UserRole.valueOf(resultSet.getString("role")),
                        AccountStatus.valueOf(resultSet.getString("account_status")),
                        resultSet.getTimestamp("registration_date").toInstant()
                ));
        return new AdminUserPage(content, total);
    }
}
