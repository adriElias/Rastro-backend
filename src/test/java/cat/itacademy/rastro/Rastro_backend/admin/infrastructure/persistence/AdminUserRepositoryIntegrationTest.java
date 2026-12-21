package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.persistence;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserPage;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.sql.init.mode=never",
        "JWT_SECRET=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "JWT_ISSUER=rastro-backend",
        "JWT_ACCESS_TOKEN_TTL_SECONDS=900"
})
class AdminUserRepositoryIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("rastro_admin_listing_test")
            .withUsername("rastro_integration")
            .withPassword("rastro_integration");

    @Autowired
    private AdminUserRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<UUID> insertedIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        insertedIds.forEach(id -> jdbcTemplate.update("delete from app_user where id = ?", id));
        insertedIds.clear();
    }

    @Test
    void shouldSearchFilterAndPaginateInPostgresWithStableRegistrationOrdering() {
        UUID older = insertUser("Ana", "Lopez", "ana@example.com", "ADMIN", "ACTIVE",
                Instant.parse("2026-01-01T10:00:00Z"));
        UUID newer = insertUser("Anabel", "Garcia", "anabel@example.com", "ADMIN", "BLOCKED",
                Instant.parse("2026-01-02T10:00:00Z"));
        insertUser("Marco", "Perez", "marco@example.com", "USER", "ACTIVE",
                Instant.parse("2026-01-03T10:00:00Z"));

        AdminUserPage page = repository.findUsers("ANA", UserRole.ADMIN, AccountStatus.BLOCKED, 0, 20);

        assertEquals(1, page.totalElements());
        assertEquals(newer, page.content().getFirst().id());
        assertFalse(page.content().toString().contains("private-phone-value"));
        AdminUserPage ordered = repository.findUsers(null, null, null, 0, 1);
        assertEquals(3, ordered.totalElements());
        assertNotEquals(older, ordered.content().getFirst().id());
        assertEquals("Marco", ordered.content().getFirst().name());
    }

    private UUID insertUser(String name, String lastName, String email, String role, String status, Instant date) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                        insert into app_user (id, name, last_name, email, password_hash, phone_number,
                                              registration_date, role, account_status)
                        values (?, ?, ?, ?, 'not-a-real-password-hash', 'private-phone-value', ?,
                                cast(? as user_role_enum), cast(? as account_status_enum))
                        """, id, name, lastName, email, java.sql.Timestamp.from(date), role, status);
        insertedIds.add(id);
        return id;
    }
}
