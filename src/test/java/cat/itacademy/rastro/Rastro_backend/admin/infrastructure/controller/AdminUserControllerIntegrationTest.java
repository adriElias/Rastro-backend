package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.controller;

import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.security.JwtTokenIssuer;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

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

    private final List<UUID> insertedIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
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

    private String adminBearer(UUID adminId) {
        User administrator = new User(new UserId(adminId), "Admin", "Person", new Email("admin@example.com"),
                new PasswordHash("stored-test-hash"), null, Instant.now(), UserRole.ADMIN, AccountStatus.ACTIVE);
        String token = new JwtTokenIssuer(SIGNING_KEY, "rastro-backend", Duration.ofMinutes(15), Clock.systemUTC())
                .issueAccessToken(administrator);
        return "Bearer " + token;
    }
}
