package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.controller;

import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.security.JwtTokenIssuer;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAccountStatusService;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserConflictException;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAccountStatusResult;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.Email;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.PasswordHash;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutionException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.sql.init.mode=never",
        "JWT_SECRET=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "JWT_ISSUER=rastro-backend",
        "JWT_ACCESS_TOKEN_TTL_SECONDS=900"
})
@AutoConfigureMockMvc
class AdminUserControllerIntegrationTest {

    private static final byte[] SIGNING_KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("rastro_admin_api_test")
            .withUsername("rastro_integration")
            .withPassword("rastro_integration");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminAccountStatusService accountStatusService;

    private final List<UUID> insertedIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        insertedIds.forEach(id -> jdbcTemplate.update(
                "delete from admin_audit where administrator_id = ? or target_user_id = ?", id, id));
        insertedIds.forEach(id -> jdbcTemplate.update("delete from app_user where id = ?", id));
        insertedIds.clear();
    }

    @Test
    void shouldReturnDetailsAndNoStoreHeader() throws Exception {
        UUID adminId = insertUser("Admin", "Person", "admin@example.com", "ADMIN", "ACTIVE");
        UUID userId = insertUser("Marta", "Garcia", "marta@example.com", "USER", "ACTIVE");

        mockMvc.perform(get("/api/v1/admin/users/" + userId).header(HttpHeaders.AUTHORIZATION, adminBearer(adminId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("marta@example.com"))
                .andExpect(jsonPath("$.phoneNumber").value("555123456"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void shouldReturnFilteredUserPageWithoutPhoneOrCredentialFields() throws Exception {
        UUID adminId = insertUser("Admin", "Person", "admin@example.com", "ADMIN", "ACTIVE");
        UUID userId = insertUser("Marta", "Garcia", "marta@example.com", "USER", "ACTIVE");

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer(adminId))
                        .param("search", "mArTa")
                        .param("role", "USER")
                        .param("accountStatus", "ACTIVE")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.content[0].id").value(userId.toString()))
                .andExpect(jsonPath("$.content[0].name").value("Marta"))
                .andExpect(jsonPath("$.content[0].phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
    }

    @Test
    void shouldRejectProtectedPatchPropertiesAndPreserveAccountData() throws Exception {
        UUID adminId = insertUser("Admin", "Person", "admin@example.com", "ADMIN", "ACTIVE");
        UUID userId = insertUser("Marta", "Garcia", "marta@example.com", "USER", "ACTIVE");

        mockMvc.perform(patch("/api/v1/admin/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer(adminId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Maria\",\"email\":\"changed@example.com\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/admin/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer(adminId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Marta"))
                .andExpect(jsonPath("$.email").value("marta@example.com"));
        assertEquals(0, auditCount("PROFILE_UPDATED", userId));
    }

    @Test
    void shouldPatchOnlyAllowedFields() throws Exception {
        UUID adminId = insertUser("Admin", "Person", "admin@example.com", "ADMIN", "ACTIVE");
        UUID userId = insertUser("Marta", "Garcia", "marta@example.com", "USER", "ACTIVE");

        mockMvc.perform(patch("/api/v1/admin/users/" + userId)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer(adminId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Maria\",\"phoneNumber\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria"))
                .andExpect(jsonPath("$.lastName").value("Garcia"))
                .andExpect(jsonPath("$.phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.email").value("marta@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"));
        assertEquals(1, auditCount("PROFILE_UPDATED", userId));
    }

    @Test
    void shouldBlockAndReactivateAccountForThePreviouslyIssuedJwt() throws Exception {
        UUID adminId = insertUser("Admin", "Person", "admin@example.com", "ADMIN", "ACTIVE");
        UUID userId = insertUser("Marta", "Garcia", "marta@example.com", "USER", "ACTIVE");
        String oldUserBearer = userBearer(userId);

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, oldUserBearer))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/users/" + userId + "/block")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer(adminId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountStatus").value("BLOCKED"))
                .andExpect(jsonPath("$.changed").value(true));
        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, oldUserBearer))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
        assertEquals(1, auditCount("BLOCK", userId));

        mockMvc.perform(post("/api/v1/admin/users/" + userId + "/reactivate")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer(adminId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"));
        assertEquals(1, auditCount("REACTIVATE", userId));
        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, oldUserBearer))
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectSelfBlockAndBlockingLastActiveAdministrator() throws Exception {
        UUID adminId = insertUser("Admin", "Person", "admin@example.com", "ADMIN", "ACTIVE");

        mockMvc.perform(post("/api/v1/admin/users/" + adminId + "/block")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer(adminId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SELF_BLOCKING"));
        assertEquals(0, auditCount("BLOCK", adminId));

        AdminUserConflictException conflict = assertThrows(AdminUserConflictException.class,
                () -> accountStatusService.block(UUID.randomUUID(), adminId));
        assertEquals("LAST_ACTIVE_ADMIN", conflict.code());
    }

    @Test
    void repeatedAccountOperationShouldBeIdempotent() throws Exception {
        UUID adminId = insertUser("Admin", "Person", "admin@example.com", "ADMIN", "ACTIVE");
        UUID userId = insertUser("Marta", "Garcia", "marta@example.com", "USER", "ACTIVE");
        String administrator = adminBearer(adminId);

        mockMvc.perform(post("/api/v1/admin/users/" + userId + "/block")
                        .header(HttpHeaders.AUTHORIZATION, administrator))
                .andExpect(status().isOk()).andExpect(jsonPath("$.changed").value(true));
        mockMvc.perform(post("/api/v1/admin/users/" + userId + "/block")
                        .header(HttpHeaders.AUTHORIZATION, administrator))
                .andExpect(status().isOk()).andExpect(jsonPath("$.changed").value(false));
        assertEquals(1, auditCount("BLOCK", userId));
    }

    @Test
    void concurrentAdministratorBlocksMustLeaveOneActiveAdministrator() throws Exception {
        UUID firstAdminId = insertUser("Admin", "First", "admin-first@example.com", "ADMIN", "ACTIVE");
        UUID secondAdminId = insertUser("Admin", "Second", "admin-second@example.com", "ADMIN", "ACTIVE");
        var executor = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Object>> transitions = List.of(
                    () -> accountStatusService.block(secondAdminId, firstAdminId),
                    () -> accountStatusService.block(firstAdminId, secondAdminId)
            );
            var results = executor.invokeAll(transitions);
            int successfulTransitions = 0;
            int conflicts = 0;
            for (var result : results) {
                try {
                    if (((AdminAccountStatusResult) result.get()).changed()) successfulTransitions++;
                } catch (ExecutionException exception) {
                    if (exception.getCause() instanceof AdminUserConflictException conflict
                            && "LAST_ACTIVE_ADMIN".equals(conflict.code())) conflicts++;
                    else throw exception;
                }
            }
            assertEquals(1, successfulTransitions);
            assertEquals(1, conflicts);
            Integer activeAdministrators = jdbcTemplate.queryForObject(
                    "select count(*) from app_user where role = 'ADMIN'::user_role_enum "
                            + "and account_status = 'ACTIVE'::account_status_enum", Integer.class);
            assertEquals(1, activeAdministrators);
            assertEquals(1, jdbcTemplate.queryForObject(
                    "select count(*) from admin_audit where operation = 'BLOCK'", Integer.class));
        } finally {
            executor.shutdownNow();
        }
    }

    private UUID insertUser(String name, String lastName, String email, String role, String accountStatus) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                        insert into app_user (id, name, last_name, email, password_hash, phone_number, role, account_status)
                        values (?, ?, ?, ?, 'test-hash-never-returned', '555123456',
                                cast(? as user_role_enum), cast(? as account_status_enum))
                        """, id, name, lastName, email, role, accountStatus);
        insertedIds.add(id);
        return id;
    }

    private int auditCount(String operation, UUID targetUserId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from admin_audit where operation = ? and target_user_id = ?",
                Integer.class, operation, targetUserId);
    }

    private String adminBearer(UUID adminId) {
        User administrator = new User(new UserId(adminId), "Admin", "Person", new Email("admin@example.com"),
                new PasswordHash("stored-test-hash"), null, Instant.now(), UserRole.ADMIN, AccountStatus.ACTIVE);
        String token = new JwtTokenIssuer(SIGNING_KEY, "rastro-backend", Duration.ofMinutes(15), Clock.systemUTC())
                .issueAccessToken(administrator);
        return "Bearer " + token;
    }

    private String userBearer(UUID userId) {
        User user = new User(new UserId(userId), "Marta", "Garcia", new Email("marta@example.com"),
                new PasswordHash("stored-test-hash"), null, Instant.now(), UserRole.USER, AccountStatus.ACTIVE);
        String token = new JwtTokenIssuer(SIGNING_KEY, "rastro-backend", Duration.ofMinutes(15), Clock.systemUTC())
                .issueAccessToken(user);
        return "Bearer " + token;
    }
}
