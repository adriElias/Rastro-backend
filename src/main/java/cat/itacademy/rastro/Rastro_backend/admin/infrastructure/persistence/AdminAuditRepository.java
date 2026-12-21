package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.persistence;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAuditEntry;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAuditPort;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AdminAuditRepository implements AdminAuditPort {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public AdminAuditRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void record(AdminAuditEntry entry) {
        jdbcTemplate.update("""
                        insert into admin_audit (administrator_id, target_user_id, operation,
                                                 previous_status, new_status, outcome)
                        values (:administratorId, :targetUserId, :operation, :previousStatus, :newStatus, :outcome)
                        """, new MapSqlParameterSource()
                .addValue("administratorId", entry.administratorId())
                .addValue("targetUserId", entry.targetUserId())
                .addValue("operation", entry.operation().name())
                .addValue("previousStatus", entry.previousStatus() == null ? null : entry.previousStatus().name())
                .addValue("newStatus", entry.newStatus() == null ? null : entry.newStatus().name())
                .addValue("outcome", entry.outcome()));
    }
}
