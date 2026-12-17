package cat.itacademy.rastro.Rastro_backend.infrastructure.persistence;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class FoundReportMigrationSafetyIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("found_migration_safety_test")
            .withUsername("rastro_integration")
            .withPassword("rastro_integration");

    @Test
    void refusesToInventDatesForLegacyFoundReportsAndPreservesTheirData() throws Exception {
        Flyway v5 = flyway("5");
        v5.migrate();
        UUID userId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
            try (PreparedStatement user = connection.prepareStatement("""
                    INSERT INTO app_user (id, name, last_name, email, password_hash)
                    VALUES (?, 'Found', 'Reporter', ?, 'hash')
                    """)) {
                user.setObject(1, userId);
                user.setString(2, userId + "@example.com");
                user.executeUpdate();
            }
            try (PreparedStatement location = connection.prepareStatement(
                    "INSERT INTO location (id, latitude, longitude) VALUES (?, 41.3, 2.1)")) {
                location.setObject(1, locationId);
                location.executeUpdate();
            }
            try (PreparedStatement report = connection.prepareStatement("""
                    INSERT INTO post (id, user_id, title, description, animal_type_id, publication_status_id,
                                      post_type, location_id, search_radius, created_date, last_update)
                    VALUES (?, ?, 'Legacy found animal', 'Historical report',
                            (SELECT id FROM animal_type WHERE title = 'DOG'),
                            (SELECT id FROM publication_status WHERE title = 'ACTIVE'),
                            'FOUND', ?, 5.00, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """)) {
                report.setObject(1, reportId);
                report.setObject(2, userId);
                report.setObject(3, locationId);
                report.executeUpdate();
            }
        }

        FlywayException failure = assertThrows(FlywayException.class, () -> flyway("6").migrate());

        StringBuilder messages = new StringBuilder();
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            messages.append(cause.getMessage()).append(' ');
        }
        assertTrue(messages.toString().contains("legacy FOUND reports exist without a reliable found date"));
        try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             PreparedStatement report = connection.prepareStatement("SELECT id FROM post WHERE id = ?");
             PreparedStatement column = connection.prepareStatement("""
                     SELECT EXISTS (SELECT 1 FROM information_schema.columns
                                    WHERE table_schema = 'public' AND table_name = 'post' AND column_name = 'found_at')
                     """)) {
            report.setObject(1, reportId);
            try (ResultSet result = report.executeQuery()) {
                assertTrue(result.next());
                assertEquals(reportId, result.getObject("id", UUID.class));
            }
            try (ResultSet result = column.executeQuery()) {
                assertNotNull(result);
                result.next();
                assertFalse(result.getBoolean(1));
            }
        }
    }

    private Flyway flyway(String target) {
        return Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .target(target).load();
    }
}
