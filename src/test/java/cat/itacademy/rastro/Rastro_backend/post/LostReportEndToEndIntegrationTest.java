package cat.itacademy.rastro.Rastro_backend.post;

import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.security.JwtTokenIssuer;
import cat.itacademy.rastro.Rastro_backend.image.client.CloudinaryImageClient;
import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.Email;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.PasswordHash;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.mode=never",
        "JWT_SECRET=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "JWT_ISSUER=rastro-backend",
        "JWT_ACCESS_TOKEN_TTL_SECONDS=900"
})
@AutoConfigureMockMvc
class LostReportEndToEndIntegrationTest {

    private static final UUID USER_ID = UUID.fromString("8b24cc18-f243-4dc6-a809-c755c28d61a4");
    private static final UUID MISSING_USER_ID = UUID.fromString("98d4cb4e-e4f0-4a18-83d1-d66822076379");
    private static final UUID OTHER_USER_ID = UUID.fromString("b482c450-b4bb-4f0c-847a-c91e02d4ed59");
    private static final byte[] SIGNING_KEY = Base64.getDecoder().decode(
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
    );

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("lost_report_e2e_test")
                    .withUsername("rastro_integration")
                    .withPassword("rastro_integration");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CloudinaryImageClient imageClient;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearReportsAndUsers() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM moderation");
            statement.executeUpdate("DELETE FROM post");
            statement.executeUpdate("DELETE FROM location");
            statement.executeUpdate("DELETE FROM app_user");
        }
    }

    @Test
    void shouldUploadAndPersistImageMetadataWithoutCallingCloudinary() throws Exception {
        insertUser(USER_ID);
        byte[] png = pngBytes();
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId,
                    "https://res.cloudinary.com/demo/image/upload/" + publicId.value() + ".png");
        });

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals()))
                        .file(new MockMultipartFile("photo", "pet.png", "image/png", png)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photoUrl").value(startsWith("https://res.cloudinary.com/")));

        StoredReport report = storedReport();
        assertEquals("Lost dog", report.title());
        assertEquals("Brown dog with a blue collar", report.description());
        assertNotNull(report.photo());
        assertTrue(report.photoPublicId().startsWith("rastro/lost-reports/"));
        assertEquals(report.locationId(), report.persistedLocationId());
        assertEquals(Instant.parse("2026-11-20T17:30:00Z"), report.lostAt());
        assertNotNull(report.createdDate());
        assertEquals(report.createdDate(), report.lastUpdate());
        ArgumentCaptor<ImagePublicId> uploadedPublicId = ArgumentCaptor.forClass(ImagePublicId.class);
        verify(imageClient).upload(uploadedPublicId.capture(), eq(ImageFormat.PNG), any());
        assertEquals(uploadedPublicId.getValue().value(), report.photoPublicId());
        verify(imageClient, never()).delete(any());
    }

    @Test
    void shouldCreateFoundReportWithExactCreatorCoordinatesAndPersistSafekeeping() throws Exception {
        insertUser(USER_ID);
        String report = """
                {
                  "title": "Found dog",
                  "description": "Brown dog near the park",
                  "animalType": "DOG",
                  "foundAt": "2026-12-15T17:30:00+01:00",
                  "latitude": 41.387400,
                  "longitude": 2.168600,
                  "searchRadiusKm": 5.00,
                  "isSafekeeping": true,
                  "ownerContactAllowed": true
                }
                """;

        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(report)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.animalType").value("DOG"))
                .andExpect(jsonPath("$.isSafekeeping").value(true))
                .andExpect(jsonPath("$.ownerContactAllowed").value(true))
                .andExpect(jsonPath("$.latitude").value(41.3874))
                .andExpect(jsonPath("$.longitude").value(2.1686))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.foundAt").value("2026-12-15T16:30:00Z"));

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT p.post_type, p.found_at, p.lost_at, p.is_safekeeping,
                            p.owner_contact_allowed, p.user_id, l.latitude, l.longitude
                     FROM post p JOIN location l ON l.id = p.location_id
                     WHERE p.post_type = 'FOUND'
                     """);
             ResultSet result = statement.executeQuery()) {
            assertTrue(result.next());
            assertEquals("FOUND", result.getString("post_type"));
            assertEquals(Instant.parse("2026-12-15T16:30:00Z"), result.getObject("found_at", OffsetDateTime.class).toInstant());
            assertNull(result.getObject("lost_at"));
            assertTrue(result.getBoolean("is_safekeeping"));
            assertTrue(result.getBoolean("owner_contact_allowed"));
            assertEquals(USER_ID, result.getObject("user_id", UUID.class));
            assertEquals(new BigDecimal("41.387400"), result.getBigDecimal("latitude"));
            assertEquals(new BigDecimal("2.168600"), result.getBigDecimal("longitude"));
            assertFalse(result.next());
        }
    }

    @Test
    void shouldRequireAuthenticationAndExplicitSafekeepingForFoundCreation() throws Exception {
        insertUser(USER_ID);
        String withoutSafekeeping = """
                {"title":"Found dog","description":"Description","animalType":"DOG",
                 "foundAt":"2026-12-15T17:30:00Z","latitude":41.3,"longitude":2.1,"searchRadiusKm":5}
                """;

        mockMvc.perform(multipart("/api/v1/found-reports").file(reportPart(withoutSafekeeping)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(withoutSafekeeping)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("isSafekeeping"));
        assertEquals(0, countRows("post"));
        verifyNoInteractions(imageClient);
    }

    @Test
    void shouldListOnlyActiveOwnedReportsTogetherInStableNewestFirstOrder() throws Exception {
        insertUser(USER_ID);
        insertUser(OTHER_USER_ID);
        Instant sameTime = Instant.parse("2026-12-10T12:00:00Z");
        UUID olderLost = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID tiedFound = UUID.fromString("00000000-0000-0000-0000-000000000003");
        UUID tiedLost = UUID.fromString("00000000-0000-0000-0000-000000000002");
        insertMyReport(olderLost, USER_ID, "LOST", "ACTIVE", sameTime.minusSeconds(1));
        insertMyReport(tiedLost, USER_ID, "LOST", "ACTIVE", sameTime);
        insertMyReport(tiedFound, USER_ID, "FOUND", "ACTIVE", sameTime);
        insertMyReport(UUID.randomUUID(), OTHER_USER_ID, "FOUND", "ACTIVE", sameTime.plusSeconds(5));
        insertMyReport(UUID.randomUUID(), USER_ID, "FOUND", "CLOSED", sameTime.plusSeconds(10));

        mockMvc.perform(get("/api/v1/reports/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].id").value(tiedFound.toString()))
                .andExpect(jsonPath("$.content[0].type").value("FOUND"))
                .andExpect(jsonPath("$.content[1].id").value(tiedLost.toString()))
                .andExpect(jsonPath("$.content[1].type").value("LOST"))
                .andExpect(jsonPath("$.content[2].id").value(olderLost.toString()))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].ownerId").doesNotExist())
                .andExpect(jsonPath("$.content[0].latitude").doesNotExist())
                .andExpect(jsonPath("$.content[0].longitude").doesNotExist())
                .andExpect(jsonPath("$.content[0].phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.content[0].photoPublicId").doesNotExist());
    }

    @Test
    void shouldFilterOwnedReportsBeforePaginationAndReturnScopedTotals() throws Exception {
        insertUser(USER_ID);
        insertUser(OTHER_USER_ID);
        Instant time = Instant.parse("2026-12-10T12:00:00Z");
        insertMyReport(UUID.fromString("10000000-0000-0000-0000-000000000001"), USER_ID, "LOST", "ACTIVE", time);
        insertMyReport(UUID.fromString("10000000-0000-0000-0000-000000000002"), USER_ID, "FOUND", "ACTIVE", time.plusSeconds(1));
        insertMyReport(UUID.fromString("10000000-0000-0000-0000-000000000003"), USER_ID, "LOST", "ACTIVE", time.plusSeconds(2));
        insertMyReport(UUID.fromString("10000000-0000-0000-0000-000000000004"), OTHER_USER_ID, "LOST", "ACTIVE", time.plusSeconds(3));

        mockMvc.perform(get("/api/v1/reports/me").param("page", "0").param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/v1/reports/me").param("page", "1").param("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(get("/api/v1/reports/me").param("type", "LOST").param("size", "1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("LOST"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/v1/reports/me").param("type", "FOUND")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].type").value("FOUND"))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/reports/me").param("userId", OTHER_USER_ID.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void shouldRejectMissingOrInvalidAuthenticationAndInvalidQueryParameters() throws Exception {
        mockMvc.perform(get("/api/v1/reports/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/reports/me").header(HttpHeaders.AUTHORIZATION, "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/reports/me").header(HttpHeaders.AUTHORIZATION, bearer(expiredTokenFor(USER_ID))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/reports/me").param("type", "OTHER")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(get("/api/v1/reports/me").param("page", "-1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(get("/api/v1/reports/me").param("size", "51")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void shouldReturnEmptyPageForOwnerWithoutReportsAndBeyondLastPage() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(get("/api/v1/reports/me").param("page", "100")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    private void insertMyReport(UUID id, UUID ownerId, String type, String status, Instant createdAt) throws Exception {
        UUID locationId = UUID.randomUUID();
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO location (id, latitude, longitude) VALUES (?, 41.387400, 2.168600)")) {
                statement.setObject(1, locationId);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO post (id, user_id, title, photo, description, animal_type_id, created_date,
                        last_update, publication_status_id, is_safekeeping, approx_age, age_unit, post_type,
                        location_id, search_radius, lost_at, found_at, owner_contact_allowed)
                    SELECT ?, ?, ?, NULL, 'Report description', animal.id, ?, ?, publication.id, false,
                        NULL, NULL, CAST(? AS post_type_enum), ?, 2.50,
                        CASE WHEN ? = 'LOST' THEN ? ELSE NULL END,
                        CASE WHEN ? = 'FOUND' THEN ? ELSE NULL END, false
                    FROM animal_type animal, publication_status publication
                    WHERE animal.title = 'DOG' AND publication.title = ?
                    """)) {
                statement.setObject(1, id);
                statement.setObject(2, ownerId);
                statement.setString(3, type + " report " + id);
                statement.setObject(4, OffsetDateTime.ofInstant(createdAt, java.time.ZoneOffset.UTC));
                statement.setObject(5, OffsetDateTime.ofInstant(createdAt, java.time.ZoneOffset.UTC));
                statement.setString(6, type);
                statement.setObject(7, locationId);
                statement.setString(8, type);
                statement.setObject(9, OffsetDateTime.ofInstant(createdAt, java.time.ZoneOffset.UTC));
                statement.setString(10, type);
                statement.setObject(11, OffsetDateTime.ofInstant(createdAt, java.time.ZoneOffset.UTC));
                statement.setString(12, status);
                assertEquals(1, statement.executeUpdate());
            }
        }
    }

    @Test
    void shouldUploadOptionalFoundPhotographIntoItsOwnManagedNamespace() throws Exception {
        insertUser(USER_ID);
        when(imageClient.upload(any(), eq(ImageFormat.PNG), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId,
                    "https://res.cloudinary.com/demo/image/upload/" + publicId.value() + ".png");
        });
        String report = """
                {"title":"Found cat","description":"Black cat near the square","animalType":"CAT",
                 "foundAt":"2026-12-15T10:00:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":1,"isSafekeeping":false}
                """;

        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(report))
                        .file(new MockMultipartFile("photo", "found.png", "image/png", pngBytes())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photoUrl").value(startsWith("https://res.cloudinary.com/")))
                .andExpect(jsonPath("$.isSafekeeping").value(false));

        ArgumentCaptor<ImagePublicId> publicId = ArgumentCaptor.forClass(ImagePublicId.class);
        verify(imageClient).upload(publicId.capture(), eq(ImageFormat.PNG), any());
        assertTrue(publicId.getValue().value().startsWith("rastro/found-reports/"));
        assertEquals(1, countRows("post"));
    }

    @Test
    void shouldRejectProtectedFoundFieldsAndNonBooleanSafekeepingBeforeUploading() throws Exception {
        insertUser(USER_ID);
        String valid = """
                {"title":"Found cat","description":"Description","animalType":"CAT",
                 "foundAt":"2026-12-15T10:00:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":1,"isSafekeeping":false}
                """;

        for (String invalid : java.util.List.of(
                valid.replaceFirst("\\}$", ", \"userId\": \"" + UUID.randomUUID() + "\" }"),
                valid.replace("\"isSafekeeping\":false", "\"isSafekeeping\":\"false\"")
        )) {
            mockMvc.perform(multipart("/api/v1/found-reports")
                            .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                            .file(reportPart(invalid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        assertEquals(0, countRows("post"));
        verifyNoInteractions(imageClient);
    }

    @Test
    void shouldRejectReservedClientImageFieldsWithoutUploading() throws Exception {
        insertUser(USER_ID);

        for (String field : java.util.List.of("photoUrl", "photo_url", "publicId", "public_id")) {
            String reportJson = validRequestWithoutOptionals().replaceFirst("\\}$",
                    ", \"" + field + "\": null }");
            mockMvc.perform(multipart("/api/v1/lost-reports")
                            .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                            .file(reportPart(reportJson)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }

        verifyNoInteractions(imageClient);
        assertEquals(0, countRows("post"));
    }

    @Test
    void shouldRejectCorruptImageBeforeStorageIsCalled() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals()))
                        .file(new MockMultipartFile("photo", "pet.png", "image/png",
                                new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IMAGE"));

        verifyNoInteractions(imageClient);
        assertEquals(0, countRows("post"));
    }

    @Test
    void shouldRejectDuplicatePhotoPartsWithoutUploading() throws Exception {
        insertUser(USER_ID);
        byte[] png = pngBytes();

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals()))
                        .file(new MockMultipartFile("photo", "one.png", "image/png", png))
                        .file(new MockMultipartFile("photo", "two.png", "image/png", png)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(imageClient);
        assertEquals(0, countRows("post"));
    }

    @Test
    void shouldAcceptJsonReportPartWithCharsetParameter() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals(), "application/json;charset=UTF-8")))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldRejectReportPartWithUnsupportedOrMisleadingMimeType() throws Exception {
        insertUser(USER_ID);

        for (String contentType : List.of("text/plain", "application/jsonp", "application/json-extra")) {
            mockMvc.perform(multipart("/api/v1/lost-reports")
                            .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                            .file(reportPart(validRequestWithoutOptionals(), contentType)))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        }

        verifyNoInteractions(imageClient);
        assertEquals(0, countRows("post"));
    }

    @Test
    void shouldRejectDuplicateReportParts() throws Exception {
        insertUser(USER_ID);
        MockMultipartFile report = reportPart(validRequestWithoutOptionals());

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(report)
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertEquals(0, countRows("post"));
        verifyNoInteractions(imageClient);
    }

    @Test
    void shouldRejectMissingReportPart() throws Exception {
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(new MockMultipartFile("photo", "pet.png", "image/png", pngBytes())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void shouldRejectLegacyJsonContractWithValidAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestWithoutOptionals()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void shouldPreserveLoginAndRegistrationMediaTypeErrors() throws Exception {
        String loginBody = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not-json"))
                .andExpect(status().isUnsupportedMediaType())
                .andReturn().getResponse().getContentAsString();
        String registrationBody = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not-json"))
                .andExpect(status().isUnsupportedMediaType())
                .andReturn().getResponse().getContentAsString();

        assertFalse(loginBody.contains("UNSUPPORTED_MEDIA_TYPE"));
        assertFalse(registrationBody.contains("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void shouldRejectAnonymousRequestWithoutPersistingData() throws Exception {
        mockMvc.perform(post("/api/v1/lost-reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validRequestWithAge("2", "MONTHS")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Authentication failed"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(0));

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldCreateAndPersistLostReportForAuthenticatedUser() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("2", "MONTHS"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.title").value("Lost dog"))
                .andExpect(jsonPath("$.animalType").value("DOG"))
                .andExpect(jsonPath("$.approxAge").value(2))
                .andExpect(jsonPath("$.ageUnit").value("MONTHS"))
                .andExpect(jsonPath("$.photoUrl").doesNotExist())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        StoredReport report = storedReport();
        assertEquals(USER_ID, report.userId());
        assertEquals("LOST", report.postType());
        assertEquals("ACTIVE", report.status());
        assertEquals("DOG", report.animalType());
        assertFalse(report.safekeeping());
        assertEquals(2, report.approxAge());
        assertEquals("MONTHS", report.ageUnit());
        assertNull(report.photo());
        assertEquals(new BigDecimal("5.00"), report.searchRadius());
        assertEquals(new BigDecimal("41.387400"), report.latitude());
        assertEquals(new BigDecimal("2.168600"), report.longitude());
        assertEquals(1, countRows("location"));
    }

    @Test
    void shouldPersistApproximateAgeInYears() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("3", "YEARS"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approxAge").value(3))
                .andExpect(jsonPath("$.ageUnit").value("YEARS"));

        StoredReport report = storedReport();
        assertEquals(3, report.approxAge());
        assertEquals("YEARS", report.ageUnit());
    }

    @Test
    void shouldPersistUnknownAgeAndMissingPhotoAsNull() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approxAge").doesNotExist())
                .andExpect(jsonPath("$.ageUnit").doesNotExist())
                .andExpect(jsonPath("$.photoUrl").doesNotExist());

        StoredReport report = storedReport();
        assertNull(report.approxAge());
        assertNull(report.ageUnit());
        assertNull(report.photo());
    }

    @Test
    void shouldReportMissingRequiredFieldsWithoutPersistingData() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart("{}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("The lost report request is invalid"))
                .andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder(
                        "title",
                        "description",
                        "animalType",
                        "lostAt",
                        "latitude",
                        "longitude",
                        "searchRadiusKm"
                )));

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldRejectFractionalApproximateAgeWithoutTruncatingOrPersisting() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("2.5", "YEARS"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(0));

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldRejectIncompleteApproximateAgeWithoutPersistingData() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("3", "null"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("ageUnit"));

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldRejectUnknownAgeUnitWithoutPersistingData() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("3", "WEEKS"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(0));

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldEnforceUnitSpecificAgeRangesForAllReportWriteOperations() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("41", "YEARS"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("approxAge"))
                .andExpect(jsonPath("$.fieldErrors[0].message")
                        .value("Age must be a whole number between 1 and 40 years."));

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID lostId = reportId("LOST");
        mockMvc.perform(put("/api/v1/lost-reports/{id}", lostId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateRequest("Lost dog", "Description", "DOG", "2026-11-20T17:30:00Z",
                                "41.387400", "2.168600", "5.00", "41", "YEARS", false)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("approxAge"))
                .andExpect(jsonPath("$.fieldErrors[0].message")
                        .value("Age must be a whole number between 1 and 40 years."));

        String foundRequest = """
                {"title":"Found dog","description":"Description","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":5,"approxAge":481,"ageUnit":"MONTHS",
                 "isSafekeeping":false,"ownerContactAllowed":false}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(foundRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("approxAge"))
                .andExpect(jsonPath("$.fieldErrors[0].message")
                        .value("Age must be a whole number between 1 and 480 months."));

        String validFound = """
                {"title":"Found dog","description":"Description","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":5,"isSafekeeping":false,"ownerContactAllowed":false}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(validFound)))
                .andExpect(status().isCreated());
        UUID foundId = reportId("FOUND");
        String invalidFoundUpdate = """
                {"title":"Found dog","description":"Description","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":5,"approxAge":481,"ageUnit":"MONTHS",
                 "isSafekeeping":false,"ownerContactAllowed":false}
                """;
        mockMvc.perform(put("/api/v1/found-reports/{id}", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(invalidFoundUpdate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("approxAge"))
                .andExpect(jsonPath("$.fieldErrors[0].message")
                        .value("Age must be a whole number between 1 and 480 months."));
    }

    @Test
    void shouldRejectDecimalAndExtremelyLargeJsonAgesWithoutPersisting() throws Exception {
        insertUser(USER_ID);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("2.5", "YEARS"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("999999999999999999999999999999", "YEARS"))))
                .andExpect(status().isBadRequest());

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldRollbackLocationWhenPostPersistenceFails() throws Exception {
        ServletException exception = assertThrows(ServletException.class, () ->
                mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID)))
                        .file(reportPart(validRequestWithAge("3", "YEARS"))))
        );

        assertTrue(
                hasPostUserForeignKeyViolation(exception),
                "Expected fk_post_user or SQLSTATE 23503 in the exception chain"
        );
        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldCompensateCloudinaryImageAfterRealPostgresRollback() throws Exception {
        byte[] png = pngBytes();
        when(imageClient.upload(any(), eq(ImageFormat.PNG), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId,
                    "https://res.cloudinary.com/demo/image/upload/" + publicId.value() + ".png");
        });

        ServletException exception = assertThrows(ServletException.class, () ->
                mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals()))
                        .file(new MockMultipartFile("photo", "pet.png", "image/png", png)))
        );

        assertTrue(hasPostUserForeignKeyViolation(exception));
        ArgumentCaptor<ImagePublicId> uploadedPublicId = ArgumentCaptor.forClass(ImagePublicId.class);
        ArgumentCaptor<ImagePublicId> deletedPublicId = ArgumentCaptor.forClass(ImagePublicId.class);
        verify(imageClient).upload(uploadedPublicId.capture(), eq(ImageFormat.PNG), any());
        verify(imageClient).delete(deletedPublicId.capture());
        assertEquals(uploadedPublicId.getValue(), deletedPublicId.getValue());
        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
    }

    @Test
    void shouldDocumentProtectedLostReportEndpointInOpenApi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports'].post").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/lost-reports'].post.security[0].bearerAuth"
                ).isArray())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/lost-reports'].post.requestBody.content['multipart/form-data']"
                ).exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/lost-reports'].post.requestBody.content['multipart/form-data']"
                                + ".encoding.report.contentType"
                ).value("application/json"))
                .andExpect(jsonPath(
                        "$.components.schemas.CreateLostReportMultipartRequest.properties.photo.format"
                ).value("binary"))
                .andExpect(jsonPath(
                        "$.components.schemas.CreateLostReportRequest.properties.ageUnit.enum[0]"
                ).value("MONTHS"))
                .andExpect(jsonPath(
                        "$.components.schemas.CreateLostReportRequest.properties.ageUnit.enum[1]"
                ).value("YEARS"))
                .andExpect(jsonPath(
                        "$.components.schemas.CreateLostReportRequest.properties.approxAge.type"
                ).value("integer"))
                .andExpect(jsonPath(
                        "$.components.schemas.CreateLostReportRequest.required"
                ).value(containsInAnyOrder(
                        "title",
                        "description",
                        "animalType",
                        "lostAt",
                        "latitude",
                        "longitude",
                        "searchRadiusKm"
                )))
                .andExpect(jsonPath(
                        "$.paths['/api/v1/lost-reports'].post.responses['401']"
                                + ".content['application/json'].schema.$ref"
                ).value("#/components/schemas/ApiErrorResponse"))
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports'].post.responses['413']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports'].post.responses['415']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports'].post.responses['503']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}/edit'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}/edit'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}'].put.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}'].put.requestBody.content['application/json']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}'].put.requestBody.content['multipart/form-data']").exists())
                .andExpect(jsonPath(
                        "$.paths['/api/v1/lost-reports/{id}'].put.requestBody.content['multipart/form-data'].encoding.report.contentType"
                ).value("application/json"))
                .andExpect(jsonPath("$.components.schemas.UpdateLostReportMultipartRequest.properties.photo.format").value("binary"))
                .andExpect(jsonPath("$.components.schemas.UpdateLostReportRequest.properties.photoAction.enum").value(containsInAnyOrder("KEEP", "REPLACE", "REMOVE")))
                .andExpect(jsonPath("$.components.schemas.EditLostReportResponse.properties.createdAt").exists())
                .andExpect(jsonPath("$.components.schemas.UpdateLostReportRequest.properties.createdAt").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.UpdateLostReportJsonRequest.properties.createdAt").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}'].delete.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}'].delete.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lost-reports/{id}'].delete.responses['503']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].delete.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].delete.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].delete.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].delete.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].delete.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].delete.responses['503']").exists());
    }

    @Test
    void shouldDeleteOwnedReportAtomicallyAndMakeItUnavailable() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();

        mockMvc.perform(delete("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
        mockMvc.perform(get("/api/v1/lost-reports/{id}", reportId)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/lost-reports")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void shouldDeleteOwnedFoundReportSuccessfully() throws Exception {
        insertUser(USER_ID);
        String foundRequest = """
                {"title":"Found dog","description":"Brown dog near the park","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.387400,"longitude":2.168600,
                 "searchRadiusKm":5.00,"isSafekeeping":true}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(foundRequest)))
                .andExpect(status().isCreated());
        UUID reportId = reportId("FOUND");

        mockMvc.perform(delete("/api/v1/found-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertEquals(0, countRows("post"));
        assertEquals(0, countRows("location"));
        mockMvc.perform(get("/api/v1/found-reports/{id}", reportId)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/found-reports")).andExpect(jsonPath("$.totalElements").value(0));
        verifyNoInteractions(imageClient);
    }

    @Test
    void shouldProtectFoundDeletionAndIsolateLostReports() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID lostId = reportId("LOST");
        mockMvc.perform(delete("/api/v1/found-reports/{id}", lostId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
        String foundRequest = """
                {"title":"Found dog","description":"Brown dog near the park","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.387400,"longitude":2.168600,
                 "searchRadiusKm":5.00,"isSafekeeping":true}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(foundRequest)))
                .andExpect(status().isCreated());
        UUID foundId = reportId("FOUND");
        mockMvc.perform(delete("/api/v1/lost-reports/{id}", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
        mockMvc.perform(delete("/api/v1/found-reports/{id}", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
        mockMvc.perform(delete("/api/v1/found-reports/{id}", foundId))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE post SET publication_status_id = (SELECT id FROM publication_status WHERE title = 'RESOLVED')
                     WHERE id = ?
                     """)) {
            statement.setObject(1, foundId);
            statement.executeUpdate();
        }
        mockMvc.perform(delete("/api/v1/found-reports/{id}", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
        mockMvc.perform(delete("/api/v1/lost-reports/{id}", lostId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/found-reports/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(delete("/api/v1/found-reports/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
        assertEquals(2, countRows("post"));
        assertEquals(2, countRows("location"));
    }

    @Test
    void shouldProtectFoundReportsWithModerationHistory() throws Exception {
        insertUser(USER_ID);
        String foundRequest = """
                {"title":"Found dog","description":"Brown dog near the park","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.387400,"longitude":2.168600,
                 "searchRadiusKm":5.00,"isSafekeeping":true}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(foundRequest)))
                .andExpect(status().isCreated());
        UUID id = reportId("FOUND");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO moderation (id, post_id, admin_id, action, reason_date)
                     VALUES (?, ?, ?, 'REVIEWED', CURRENT_TIMESTAMP)
                     """)) {
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, id);
            statement.setObject(3, USER_ID);
            statement.executeUpdate();
        }
        mockMvc.perform(delete("/api/v1/found-reports/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REPORT_MODERATION_CONFLICT"));
        assertEquals(1, countRows("post"));
        assertEquals(1, countRows("location"));
    }

    @Test
    void shouldDeleteManagedFoundPhotoAfterCommitAndIgnoreExternalIdentifiers() throws Exception {
        insertUser(USER_ID);
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/managed.png");
        });
        String foundRequest = """
                {"title":"Found dog","description":"Brown dog near the park","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.387400,"longitude":2.168600,
                 "searchRadiusKm":5.00,"isSafekeeping":true}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(foundRequest))
                        .file(new MockMultipartFile("photo", "found.png", "image/png", pngBytes())))
                .andExpect(status().isCreated());
        UUID reportId = reportId("FOUND");
        ImagePublicId managed = ImagePublicId.forFoundReport(reportId);
        reset(imageClient);
        doAnswer(invocation -> { assertEquals(0, countRows("post")); return null; }).when(imageClient).delete(managed);
        mockMvc.perform(delete("/api/v1/found-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNoContent());
        verify(imageClient).delete(managed);

        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(foundRequest)))
                .andExpect(status().isCreated());
        UUID externalId = reportId("FOUND");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE post SET photo_public_id = ? WHERE id = ?")) {
            statement.setString(1, "rastro/lost-reports/" + externalId);
            statement.setObject(2, externalId);
            statement.executeUpdate();
        }
        reset(imageClient);
        mockMvc.perform(delete("/api/v1/found-reports/{id}", externalId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNoContent());
        verify(imageClient, never()).delete(any());
    }

    @Test
    void shouldRemoveFoundTagAssociationsButPreserveSharedTagAndUnrelatedReport() throws Exception {
        insertUser(USER_ID);
        String foundRequest = """
                {"title":"Found dog","description":"Brown dog near the park","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.387400,"longitude":2.168600,
                 "searchRadiusKm":5.00,"isSafekeeping":true}
                """;
        for (int index = 0; index < 2; index++) {
            mockMvc.perform(multipart("/api/v1/found-reports")
                            .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(foundRequest)))
                    .andExpect(status().isCreated());
        }
        List<UUID> ids = storedReportIds();
        UUID tagId = UUID.randomUUID();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO tag (id, title) VALUES ('" + tagId + "', 'SHARED_TAG')");
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO post_tag (post_id, tag_id) VALUES (?, ?)")) {
            for (UUID id : ids) {
                statement.setObject(1, id);
                statement.setObject(2, tagId);
                statement.addBatch();
            }
            statement.executeBatch();
        }
        mockMvc.perform(delete("/api/v1/found-reports/{id}", ids.getFirst())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNoContent());
        assertEquals(1, countRows("post"));
        assertEquals(1, countRows("location"));
        assertEquals(1, countRows("post_tag"));
        assertEquals(1, countRows("tag"));
    }

    @Test
    void shouldRejectUnauthorizedAndIneligibleDeleteWithoutDisclosingOwnership() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();

        mockMvc.perform(delete("/api/v1/lost-reports/{id}", reportId)).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
        mockMvc.perform(delete("/api/v1/lost-reports/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/lost-reports/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldPreserveReportAndPhotoWhenModerationHistoryExists() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        StoredReport report = storedReport();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO moderation (id, post_id, admin_id, action, reason_date)
                     VALUES (?, ?, ?, 'REVIEWED', CURRENT_TIMESTAMP)
                     """)) {
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, report.id());
            statement.setObject(3, USER_ID);
            statement.executeUpdate();
        }

        mockMvc.perform(delete("/api/v1/lost-reports/{id}", report.id())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REPORT_MODERATION_CONFLICT"));
        assertEquals(1, countRows("post"));
        assertEquals(1, countRows("location"));
    }

    @Test
    void shouldCleanManagedPhotoOnlyAfterConfirmedDeleteAndIgnoreLegacyPhotoUrls() throws Exception {
        insertUser(USER_ID);
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/managed.png");
        });
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals()))
                        .file(new MockMultipartFile("photo", "pet.png", "image/png", pngBytes())))
                .andExpect(status().isCreated());
        StoredReport report = storedReport();
        ImagePublicId managedId = new ImagePublicId(report.photoPublicId());
        reset(imageClient);
        doAnswer(invocation -> {
            assertEquals(0, countRows("post"), "photo cleanup must follow database commit");
            return null;
        }).when(imageClient).delete(managedId);

        mockMvc.perform(delete("/api/v1/lost-reports/{id}", report.id())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNoContent());
        verify(imageClient).delete(managedId);

        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        StoredReport legacy = storedReport();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE post SET photo = ?, photo_public_id = NULL WHERE id = ?")) {
            statement.setString(1, "https://external.example/legacy.jpg");
            statement.setObject(2, legacy.id());
            statement.executeUpdate();
        }
        reset(imageClient);
        mockMvc.perform(delete("/api/v1/lost-reports/{id}", legacy.id())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNoContent());
        verify(imageClient, never()).delete(any());
    }

    @Test
    void shouldListAndShowOnlyPublicReportFieldsWithApproximateLocation() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();

        mockMvc.perform(get("/api/v1/lost-reports").param("page", "0").param("size", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(reportId.toString()))
                .andExpect(jsonPath("$.content[0].approximateLatitude").value(41.39))
                .andExpect(jsonPath("$.content[0].approximateLongitude").value(2.17))
                .andExpect(jsonPath("$.content[0].photoPublicId").doesNotExist())
                .andExpect(jsonPath("$.content[0].userId").doesNotExist());

        mockMvc.perform(get("/api/v1/lost-reports/{id}", reportId))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.id").value(reportId.toString()))
                .andExpect(jsonPath("$.isOwner").value(false))
                .andExpect(jsonPath("$.approximateLatitude").value(41.39))
                .andExpect(jsonPath("$.photoPublicId").doesNotExist())
                .andExpect(jsonPath("$.userId").doesNotExist());

        mockMvc.perform(get("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isOwner").value(true));
    }

    @Test
    void shouldListAndShowOnlyPublicActiveFoundReportsAndProtectFoundContact() throws Exception {
        insertUser(USER_ID, "+34600111222");
        String foundRequest = """
                {"title":"Found dog","description":"Brown dog near the park","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.387400,"longitude":2.168600,
                 "searchRadiusKm":5.00,"isSafekeeping":true,"ownerContactAllowed":true}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(foundRequest)))
                .andExpect(status().isCreated());
        UUID foundId = reportId("FOUND");

        mockMvc.perform(get("/api/v1/found-reports"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.content[0].id").value(foundId.toString()))
                .andExpect(jsonPath("$.content[0].foundAt").value("2026-12-15T16:30:00Z"))
                .andExpect(jsonPath("$.content[0].isSafekeeping").value(true))
                .andExpect(jsonPath("$.content[0].approximateLatitude").value(41.39))
                .andExpect(jsonPath("$.content[0].approximateLongitude").value(2.17))
                .andExpect(jsonPath("$.content[0].latitude").doesNotExist())
                .andExpect(jsonPath("$.content[0].lostAt").doesNotExist())
                .andExpect(jsonPath("$.content[0].ownerContactAllowed").doesNotExist())
                .andExpect(jsonPath("$.content[0].photoPublicId").doesNotExist())
                .andExpect(jsonPath("$.content[0].userId").doesNotExist())
                .andExpect(jsonPath("$.content[0].email").doesNotExist())
                .andExpect(jsonPath("$.content[0].phoneNumber").doesNotExist());

        mockMvc.perform(get("/api/v1/found-reports/{id}", foundId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isOwner").value(false));
        mockMvc.perform(get("/api/v1/found-reports/{id}", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.isOwner").value(true));

        mockMvc.perform(get("/api/v1/found-reports/{id}/contact", foundId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/found-reports/{id}/contact", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.phoneNumber").value("+34600111222"))
                .andExpect(jsonPath("$.email").doesNotExist());

        mockMvc.perform(get("/api/v1/found-reports").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(get("/api/v1/found-reports").param("page", "5").param("size", "12"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(get("/api/v1/found-reports/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/lost-reports/{id}", foundId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldEditOnlyOwnedActiveFoundReportsAndKeepExactCoordinatesPrivate() throws Exception {
        insertUser(USER_ID);
        String create = """
                {"title":"Found dog","description":"Brown dog","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:45Z","latitude":41.387401,"longitude":2.168601,
                 "searchRadiusKm":5,"approxAge":4,"ageUnit":"YEARS","isSafekeeping":true,
                 "ownerContactAllowed":false}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(create)))
                .andExpect(status().isCreated());
        UUID id = reportId("FOUND");
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID lostId = reportId("LOST");

        mockMvc.perform(get("/api/v1/found-reports/{id}/edit", id))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/found-reports/{id}/edit", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/found-reports/{id}/edit", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.latitude").value(41.387401))
                .andExpect(jsonPath("$.longitude").value(2.168601))
                .andExpect(jsonPath("$.foundAt").value("2026-12-15T16:30:45Z"))
                .andExpect(jsonPath("$.isSafekeeping").value(true))
                .andExpect(jsonPath("$.photoPublicId").doesNotExist())
                .andExpect(jsonPath("$.ownerId").doesNotExist());
        mockMvc.perform(get("/api/v1/found-reports/{id}/edit", lostId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));

        String update = """
                {"title":"Updated found dog","description":"Now safely cared for","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:45Z","latitude":41.390000,"longitude":2.170000,
                 "searchRadiusKm":10,"approxAge":null,"ageUnit":null,"isSafekeeping":false,
                 "ownerContactAllowed":true}
                """;
        mockMvc.perform(put("/api/v1/found-reports/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update.replace("2026-12-15T16:30:45Z", "2099-12-15T16:30:45Z")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("foundAt"));
        mockMvc.perform(put("/api/v1/found-reports/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated found dog"))
                .andExpect(jsonPath("$.isSafekeeping").value(false))
                .andExpect(jsonPath("$.isOwner").value(true))
                .andExpect(jsonPath("$.approximateLatitude").value(41.39))
                .andExpect(jsonPath("$.latitude").doesNotExist())
                .andExpect(jsonPath("$.createdAt").exists());

        mockMvc.perform(get("/api/v1/found-reports/{id}/edit", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSafekeeping").value(false))
                .andExpect(jsonPath("$.ownerContactAllowed").value(true))
                .andExpect(jsonPath("$.approxAge").doesNotExist());
        mockMvc.perform(put("/api/v1/found-reports/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/found-reports/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(update.replace("\"title\":", "\"ownerId\":\"" + USER_ID + "\",\"title\":")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE post SET publication_status_id = (SELECT id FROM publication_status WHERE title = 'RESOLVED')
                     WHERE id = ?
                     """)) {
            statement.setObject(1, id);
            statement.executeUpdate();
        }
        mockMvc.perform(get("/api/v1/found-reports/{id}/edit", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReplaceAndRemoveFoundPhotographsWithoutOverwritingManagedAssets() throws Exception {
        insertUser(USER_ID);
        byte[] originalPng = pngBytes();
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/" + publicId.value() + ".png");
        });
        String create = """
                {"title":"Found cat","description":"Black cat","animalType":"CAT",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":5,"isSafekeeping":false,"ownerContactAllowed":false}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(create)).file(new MockMultipartFile("photo", "original.png", "image/png", originalPng)))
                .andExpect(status().isCreated());
        UUID id = reportId("FOUND");
        String replacement = """
                {"title":"Found cat","description":"Black cat","animalType":"CAT",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":5,"approxAge":null,"ageUnit":null,"isSafekeeping":false,
                 "ownerContactAllowed":false,"photoAction":"REPLACE"}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports/{id}", id)
                        .file(reportPart(replacement)).file(new MockMultipartFile("photo", "replacement.png", "image/png", pngBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUrl").value(startsWith("https://res.cloudinary.com/")));
        String updatedPhotoPublicId = photoPublicId(id);
        assertTrue(updatedPhotoPublicId.startsWith("rastro/found-reports/" + id + "/"));
        assertNotEquals("rastro/found-reports/" + id, updatedPhotoPublicId);

        String remove = replacement.replace("\"photoAction\":\"REPLACE\"", "\"photoAction\":\"REMOVE\"");
        mockMvc.perform(multipart("/api/v1/found-reports/{id}", id)
                        .file(reportPart(remove)).header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoUrl").doesNotExist());
        assertNull(photoPublicId(id));
    }

    private String photoPublicId(UUID id) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT photo_public_id FROM post WHERE id = ?")) {
            statement.setObject(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new AssertionError("Expected report photo metadata");
                return result.getString(1);
            }
        }
    }

    @Test
    void shouldExcludeInactiveFoundReportsAndFoundReportsFromLostListing() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart("""
                                {"title":"Found cat","description":"Description","animalType":"CAT",
                                 "foundAt":"2026-12-15T10:00:00Z","latitude":41.3,"longitude":2.1,
                                 "searchRadiusKm":1,"isSafekeeping":false}
                                """)))
                .andExpect(status().isCreated());
        UUID foundId = reportId("FOUND");
        mockMvc.perform(get("/api/v1/found-reports/{id}/contact", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.phoneNumber").value(org.hamcrest.Matchers.nullValue()));
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID lostId = reportId("LOST");
        mockMvc.perform(get("/api/v1/found-reports")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/found-reports/{id}", lostId)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/found-reports/{id}/contact", lostId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/lost-reports"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(lostId.toString()));
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE post SET publication_status_id = (SELECT id FROM publication_status WHERE title = 'RESOLVED')
                     WHERE id = ?
                     """)) {
            statement.setObject(1, foundId);
            statement.executeUpdate();
        }
        mockMvc.perform(get("/api/v1/found-reports"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/found-reports/{id}", foundId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/found-reports/{id}/contact", foundId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldDocumentFoundPublicAndAuthenticatedReadContractsInOpenApi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}/edit'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}/edit'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}'].put.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}/contact'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/found-reports/{id}/contact'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.components.schemas.FoundReportResponse.properties.foundAt").exists())
                .andExpect(jsonPath("$.components.schemas.FoundReportResponse.properties.isSafekeeping").exists())
                .andExpect(jsonPath("$.components.schemas.FoundReportResponse.properties.lostAt").doesNotExist());
    }

    private UUID reportId(String reportType) throws Exception {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT id FROM post WHERE post_type = CAST(? AS post_type_enum)")) {
            statement.setString(1, reportType);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new AssertionError("Expected " + reportType + " report");
                return result.getObject(1, UUID.class);
            }
        }
    }

    @Test
    void shouldRejectInvalidPaginationAndReturnAnEmptyOutOfRangePage() throws Exception {
        insertUser(USER_ID);
        for (String[] parameters : List.of(
                new String[]{"-1", "12"}, new String[]{"0", "0"},
                new String[]{"0", "51"}, new String[]{"invalid", "12"},
                new String[]{"0", "invalid"})) {
            mockMvc.perform(get("/api/v1/lost-reports")
                            .param("page", parameters[0]).param("size", parameters[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }

        mockMvc.perform(get("/api/v1/lost-reports").param("page", "5").param("size", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void shouldExcludeFoundAndNonActivePublicationsFromLostReportListing() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE post SET post_type = 'FOUND', lost_at = NULL, found_at = created_date WHERE id = ?")) {
            statement.setObject(1, reportId);
            statement.executeUpdate();
        }
        mockMvc.perform(get("/api/v1/lost-reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE post SET post_type = 'LOST', found_at = NULL, lost_at = '2026-11-20T17:30:00Z', publication_status_id =
                         (SELECT id FROM publication_status WHERE title = 'RESOLVED')
                     WHERE id = ?
                     """)) {
            statement.setObject(1, reportId);
            statement.executeUpdate();
        }
        mockMvc.perform(get("/api/v1/lost-reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/lost-reports/{id}", reportId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REPORT_NOT_FOUND"));
    }

    @Test
    void shouldPaginateInCreatedDateThenIdDescendingOrder() throws Exception {
        insertUser(USER_ID);
        for (int index = 0; index < 2; index++) {
            mockMvc.perform(multipart("/api/v1/lost-reports")
                            .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                            .file(reportPart(validRequestWithoutOptionals())))
                    .andExpect(status().isCreated());
        }
        List<UUID> reportIds = storedReportIds();
        OffsetDateTime sharedCreatedAt = OffsetDateTime.parse("2026-12-14T12:00:00Z");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     UPDATE post SET created_date = ?, last_update = ? WHERE id IN (?, ?)
                     """)) {
            statement.setObject(1, sharedCreatedAt);
            statement.setObject(2, sharedCreatedAt);
            statement.setObject(3, reportIds.get(0));
            statement.setObject(4, reportIds.get(1));
            statement.executeUpdate();
        }
        List<UUID> expectedOrder = storedReportIds();

        mockMvc.perform(get("/api/v1/lost-reports").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(expectedOrder.get(0).toString()))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/v1/lost-reports").param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(expectedOrder.get(1).toString()))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void shouldReturnOriginalEditDataOnlyToTheAuthenticatedOwner() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("4", "YEARS").replaceFirst("\\}$",
                                ", \"ownerContactAllowed\": true }"))))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();

        mockMvc.perform(get("/api/v1/lost-reports/{id}/edit", reportId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/lost-reports/{id}/edit", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/lost-reports/{id}/edit", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/lost-reports/{id}/edit", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.id").value(reportId.toString()))
                .andExpect(jsonPath("$.createdAt").value(storedReport().createdDate().toString()))
                .andExpect(jsonPath("$.latitude").value(41.3874))
                .andExpect(jsonPath("$.longitude").value(2.1686))
                .andExpect(jsonPath("$.approxAge").value(4))
                .andExpect(jsonPath("$.ageUnit").value("YEARS"))
                .andExpect(jsonPath("$.ownerContactAllowed").value(true))
                .andExpect(jsonPath("$.photoPublicId").doesNotExist())
                .andExpect(jsonPath("$.userId").doesNotExist());
    }

    @Test
    void shouldKeepHistoricalOutOfRangeAgeReadableAndLoadableForEditing() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("4", "YEARS"))))
                .andExpect(status().isCreated());
        UUID reportId = reportId("LOST");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE post SET approx_age = 41 WHERE id = ?")) {
            statement.setObject(1, reportId);
            statement.executeUpdate();
        }

        mockMvc.perform(get("/api/v1/lost-reports/{id}", reportId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approxAge").value(41));
        mockMvc.perform(get("/api/v1/lost-reports/{id}/edit", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approxAge").value(41))
                .andExpect(jsonPath("$.ageUnit").value("YEARS"));
    }

    @Test
    void shouldKeepHistoricalFoundAgeReadableAndEditableButRejectSavingItUnchanged() throws Exception {
        insertUser(USER_ID);
        String create = """
                {"title":"Found dog","description":"Description","animalType":"DOG",
                 "foundAt":"2026-12-15T16:30:00Z","latitude":41.3,"longitude":2.1,
                 "searchRadiusKm":5,"approxAge":2,"ageUnit":"MONTHS",
                 "isSafekeeping":false,"ownerContactAllowed":false}
                """;
        mockMvc.perform(multipart("/api/v1/found-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))).file(reportPart(create)))
                .andExpect(status().isCreated());
        UUID reportId = reportId("FOUND");
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE post SET approx_age = 481 WHERE id = ?")) {
            statement.setObject(1, reportId);
            statement.executeUpdate();
        }

        mockMvc.perform(get("/api/v1/found-reports/{id}", reportId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approxAge").value(481));
        mockMvc.perform(get("/api/v1/found-reports/{id}/edit", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approxAge").value(481))
                .andExpect(jsonPath("$.ageUnit").value("MONTHS"));

        String unchangedInvalidAge = create.replace("\"title\":\"Found dog\"", "\"title\":\"Updated found dog\"")
                .replace("\"approxAge\":2", "\"approxAge\":481");
        mockMvc.perform(put("/api/v1/found-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(unchangedInvalidAge))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("approxAge"))
                .andExpect(jsonPath("$.fieldErrors[0].message")
                        .value("Age must be a whole number between 1 and 480 months."));
    }

    @Test
    void shouldUpdateOwnedReportTransactionallyPreservingPhotoAndAllowRevokeContactConsent() throws Exception {
        insertUser(USER_ID, "+34600111222");
        byte[] png = pngBytes();
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/kept-photo.png");
        });
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithAge("4", "YEARS").replaceFirst("\\}$",
                                ", \"ownerContactAllowed\": true }")))
                        .file(new MockMultipartFile("photo", "pet.png", "image/png", png)))
                .andExpect(status().isCreated());
        StoredReport before = storedReport();
        UUID reportId = before.id();
        String oldPhotoUrl = before.photo();
        String oldPublicId = before.photoPublicId();

        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateRequest("Updated lost cat", "Updated description", "CAT",
                                "2026-11-18T16:45:00Z", "42.123456", "3.654321", "10.00",
                                "null", "null", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated lost cat"))
                .andExpect(jsonPath("$.animalType").value("CAT"))
                .andExpect(jsonPath("$.approximateLatitude").value(42.12))
                .andExpect(jsonPath("$.photoUrl").value(oldPhotoUrl))
                .andExpect(jsonPath("$.isOwner").value(true))
                .andExpect(jsonPath("$.photoPublicId").doesNotExist());

        StoredReport updated = storedReport();
        assertEquals(reportId, updated.id());
        assertEquals(before.userId(), updated.userId());
        assertEquals(before.createdDate(), updated.createdDate());
        assertEquals(before.locationId(), updated.locationId());
        assertEquals(oldPhotoUrl, updated.photo());
        assertEquals(oldPublicId, updated.photoPublicId());
        assertEquals("Updated lost cat", updated.title());
        assertEquals("CAT", updated.animalType());
        assertNull(updated.approxAge());
        assertNull(updated.ageUnit());
        assertEquals(new BigDecimal("42.123456"), updated.latitude());
        assertEquals(new BigDecimal("3.654321"), updated.longitude());
        assertEquals(new BigDecimal("10.00"), updated.searchRadius());

        mockMvc.perform(get("/api/v1/lost-reports/{id}/edit", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(42.123456))
                .andExpect(jsonPath("$.approxAge").doesNotExist())
                .andExpect(jsonPath("$.ownerContactAllowed").value(false));
        String grantConsent = validUpdateRequest("Updated lost cat", "Updated description", "CAT",
                "2026-11-18T16:45:00Z", "42.123456", "3.654321", "10.00",
                "null", "null", true);
        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(grantConsent))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/lost-reports/{id}/contact", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value("+34600111222"));
        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateRequest("Updated lost cat", "Updated description", "CAT",
                                "2026-11-18T16:45:00Z", "42.123456", "3.654321", "10.00",
                                "null", "null", false)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/lost-reports/{id}/contact", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value(org.hamcrest.Matchers.nullValue()));
        verify(imageClient).upload(any(), any(), any());
        verify(imageClient, never()).delete(any());
    }

    @Test
    void shouldRejectInvalidProtectedAndUnauthorizedUpdatesWithoutPartialChanges() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        StoredReport before = storedReport();
        UUID reportId = before.id();

        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateRequest(" ", "Updated description", "DOG",
                                "2026-11-18T16:45:00Z", "91.000000", "3.654321", "0",
                                "null", "null", true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        String protectedRequest = validUpdateRequest("Changed", "Changed", "DOG",
                "2026-11-18T16:45:00Z", "41.000000", "2.000000", "5.00",
                "null", "null", false).replaceFirst("\\}$", ", \"ownerId\": \"" + MISSING_USER_ID + "\" }");
        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(protectedRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        String creationDateRequest = validUpdateRequest("Changed", "Changed", "DOG",
                "2026-11-18T16:45:00Z", "41.000000", "2.000000", "5.00",
                "null", "null", false).replaceFirst("\\}$", ", \"createdAt\": \"2026-11-17T00:00:00Z\" }");
        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON).content(creationDateRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateRequest("Changed", "Changed", "DOG",
                                "2026-11-18T16:45:00Z", "41.000000", "2.000000", "5.00",
                                "null", "null", false)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/lost-reports/{id}", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateRequest("Changed", "Changed", "DOG",
                                "2026-11-18T16:45:00Z", "41.000000", "2.000000", "5.00",
                                "null", "null", false)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/lost-reports/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUpdateRequest("Changed", "Changed", "DOG",
                                "2026-11-18T16:45:00Z", "41.000000", "2.000000", "5.00",
                                "null", "null", false)))
                .andExpect(status().isNotFound());

        StoredReport after = storedReport();
        assertEquals(before.title(), after.title());
        assertEquals(before.description(), after.description());
        assertEquals(before.latitude(), after.latitude());
        assertEquals(before.longitude(), after.longitude());
        assertEquals(before.searchRadius(), after.searchRadius());
    }

    @Test
    void shouldAddReplaceAndRemoveReportPhotographsOnlyAfterTheDatabaseUpdateCommits() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();
        reset(imageClient);
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/" + publicId.value() + ".png");
        });
        java.util.List<String> deletedPublicIds = new java.util.ArrayList<>();
        doAnswer(invocation -> {
            ImagePublicId deleted = invocation.getArgument(0);
            StoredReport current = storedReport();
            assertFalse(deleted.value().equals(current.photoPublicId()), "cleanup must happen after association changes");
            deletedPublicIds.add(deleted.value());
            if (deletedPublicIds.size() == 1) throw new IllegalStateException("simulated Cloudinary cleanup failure");
            return null;
        }).when(imageClient).delete(any());

        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REPLACE")))
                        .file(new MockMultipartFile("photo", "added.png", "image/png", pngBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").isString());
        StoredReport added = storedReport();
        assertNotNull(added.photo());
        assertNotNull(added.photoPublicId());
        assertTrue(added.photoPublicId().startsWith("rastro/lost-reports/" + reportId + "/"));
        assertEquals(0, deletedPublicIds.size());

        String firstReplacementId = added.photoPublicId();
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REPLACE")))
                        .file(new MockMultipartFile("photo", "replacement.png", "image/png", pngBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isOk());
        StoredReport replaced = storedReport();
        assertNotEquals(firstReplacementId, replaced.photoPublicId());
        assertEquals(firstReplacementId, deletedPublicIds.getFirst());

        String replacementId = replaced.photoPublicId();
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REMOVE")))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value(org.hamcrest.Matchers.nullValue()));
        assertNull(storedReport().photo());
        assertNull(storedReport().photoPublicId());
        assertEquals(replacementId, deletedPublicIds.getLast());
        verify(imageClient, times(2)).upload(any(), any(), any());
        verify(imageClient, times(2)).delete(any());
    }

    @Test
    void shouldRejectInvalidPhotographActionsAndUnauthorizedUploadsBeforeCloudinary() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();
        reset(imageClient);
        MockMultipartFile image = new MockMultipartFile("photo", "pet.png", "image/png", pngBytes());

        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("KEEP")))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value(org.hamcrest.Matchers.nullValue()));

        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("KEEP"))).file(image)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REPLACE")))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REMOVE"))).file(image)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REPLACE")))
                        .file(new MockMultipartFile("photo", "fake.png", "image/png", new byte[]{1, 2, 3}))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IMAGE"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REPLACE")))
                        .file(new MockMultipartFile("photo", "one.png", "image/png", pngBytes()))
                        .file(new MockMultipartFile("photo", "two.png", "image/png", pngBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        MockMultipartFile duplicateReportPart = reportPart(validMultipartUpdateRequest("KEEP"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(duplicateReportPart).file(duplicateReportPart)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("KEEP").replaceFirst("\\}$", ", \"photoUrl\": \"https://client.test/photo.jpg\" }")))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("KEEP").replaceFirst("\\}$",
                                ", \"createdAt\": \"2026-11-17T00:00:00Z\" }")))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REPLACE"))).file(image)
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REPLACE"))).file(image)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isNotFound());

        verifyNoInteractions(imageClient);
        assertNull(storedReport().photo());
    }

    @Test
    void shouldNotDeleteLegacyPhotographsWithoutAManagedCloudinaryPublicId() throws Exception {
        insertUser(USER_ID);
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE post SET photo = ? WHERE id = ?")) {
            statement.setString(1, "https://legacy.example.test/old-photo.jpg");
            statement.setObject(2, reportId);
            statement.executeUpdate();
        }
        reset(imageClient);

        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", reportId)
                        .file(reportPart(validMultipartUpdateRequest("REMOVE")))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value(org.hamcrest.Matchers.nullValue()));

        assertNull(storedReport().photo());
        assertNull(storedReport().photoPublicId());
        verifyNoInteractions(imageClient);
    }

    @Test
    void shouldPreserveTheCurrentPhotographWhenReplacementUploadFails() throws Exception {
        insertUser(USER_ID);
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/original.png");
        });
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals()))
                        .file(new MockMultipartFile("photo", "original.png", "image/png", pngBytes())))
                .andExpect(status().isCreated());
        StoredReport before = storedReport();
        reset(imageClient);
        when(imageClient.upload(any(), any(), any()))
                .thenThrow(new cat.itacademy.rastro.Rastro_backend.image.exception.ImageUploadRequestRejectedException(
                        new IllegalArgumentException("rejected before upload")));

        mockMvc.perform(multipart("/api/v1/lost-reports/{id}", before.id())
                        .file(reportPart(validMultipartUpdateRequest("REPLACE")))
                        .file(new MockMultipartFile("photo", "replacement.png", "image/png", pngBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .with(request -> { request.setMethod("PUT"); return request; }))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("IMAGE_STORAGE_UNAVAILABLE"));

        StoredReport after = storedReport();
        assertEquals(before.photo(), after.photo());
        assertEquals(before.photoPublicId(), after.photoPublicId());
        verify(imageClient, never()).delete(any());
    }

    @Test
    void shouldCompensateReplacementImageWhenTheDatabaseUpdateRollsBack() throws Exception {
        insertUser(USER_ID);
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/original.png");
        });
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals()))
                        .file(new MockMultipartFile("photo", "original.png", "image/png", pngBytes())))
                .andExpect(status().isCreated());
        StoredReport before = storedReport();
        reset(imageClient);
        when(imageClient.upload(any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/replacement.png");
        });
        java.util.List<ImagePublicId> deleted = new java.util.ArrayList<>();
        doAnswer(invocation -> {
            deleted.add(invocation.getArgument(0));
            assertEquals(before.photoPublicId(), storedReport().photoPublicId());
            return null;
        }).when(imageClient).delete(any());
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE FUNCTION reject_lost_report_update() RETURNS trigger LANGUAGE plpgsql AS $$
                    BEGIN RAISE EXCEPTION 'simulated report update failure'; END;
                    $$
                    """);
            statement.execute("""
                    CREATE TRIGGER reject_lost_report_update BEFORE UPDATE ON post
                    FOR EACH ROW EXECUTE FUNCTION reject_lost_report_update()
                    """);
        }

        try {
            assertThrows(ServletException.class, () -> mockMvc.perform(
                    multipart("/api/v1/lost-reports/{id}", before.id())
                            .file(reportPart(validMultipartUpdateRequest("REPLACE")))
                            .file(new MockMultipartFile("photo", "replacement.png", "image/png", pngBytes()))
                            .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                            .with(request -> { request.setMethod("PUT"); return request; })
            ));
        } finally {
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute("DROP TRIGGER reject_lost_report_update ON post");
                statement.execute("DROP FUNCTION reject_lost_report_update()");
            }
        }

        assertEquals(1, deleted.size());
        assertNotEquals(before.photoPublicId(), deleted.getFirst().value());
        assertTrue(deleted.getFirst().value().startsWith("rastro/lost-reports/" + before.id() + "/"));
        StoredReport after = storedReport();
        assertEquals(before.id(), after.id());
        assertEquals(before.userId(), after.userId());
        assertEquals(before.title(), after.title());
        assertEquals(before.locationId(), after.locationId());
        assertEquals(before.latitude(), after.latitude());
        assertEquals(before.longitude(), after.longitude());
        assertEquals(before.photo(), after.photo());
        assertEquals(before.photoPublicId(), after.photoPublicId());
    }

    @Test
    void shouldRequireAuthenticationForContactAndNeverDisclosePhoneWithoutConsent() throws Exception {
        insertUser(USER_ID, "+34600111222");
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(validRequestWithoutOptionals())))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();

        mockMvc.perform(get("/api/v1/lost-reports/{id}/contact", reportId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/lost-reports/{id}/contact", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.phoneNumber").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void shouldDiscloseOwnerPhoneOnlyForAnExplicitlyConsentedReport() throws Exception {
        insertUser(USER_ID, "+34600111222");
        String report = validRequestWithoutOptionals().replaceFirst("\\}$",
                ", \"ownerContactAllowed\": true }");
        mockMvc.perform(multipart("/api/v1/lost-reports")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(USER_ID)))
                        .file(reportPart(report)))
                .andExpect(status().isCreated());
        UUID reportId = storedReport().id();

        mockMvc.perform(get("/api/v1/lost-reports/{id}", reportId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").doesNotExist());
        mockMvc.perform(get("/api/v1/lost-reports/{id}/contact", reportId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenFor(MISSING_USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value("+34600111222"))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    private boolean hasPostUserForeignKeyViolation(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof SQLException sqlException
                    && "23503".equals(sqlException.getSQLState())) {
                return true;
            }
            if (current.getMessage() != null && current.getMessage().contains("fk_post_user")) {
                return true;
            }
        }
        return false;
    }

    private void insertUser(UUID userId) throws Exception {
        insertUser(userId, null);
    }

    private void insertUser(UUID userId, String phoneNumber) throws Exception {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO app_user (id, name, last_name, email, password_hash, phone_number)
                     VALUES (?, 'Adriana', 'Elias', ?, 'hash', ?)
                     """)) {
            statement.setObject(1, userId);
            statement.setString(2, userId + "@example.com");
            statement.setString(3, phoneNumber);
            statement.executeUpdate();
        }
    }

    private StoredReport storedReport() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT p.user_id, p.id, p.title, p.description, p.post_type,
                            p.is_safekeeping, p.approx_age, p.age_unit, p.photo,
                            p.photo_public_id, p.search_radius, p.location_id,
                            p.created_date, p.last_update, p.lost_at,
                            location.id AS persisted_location_id,
                            animal.title AS animal_type,
                            status.title AS publication_status,
                            location.latitude, location.longitude
                     FROM post p
                     JOIN animal_type animal ON animal.id = p.animal_type_id
                     JOIN publication_status status ON status.id = p.publication_status_id
                     JOIN location ON location.id = p.location_id
                     """)) {
            if (!result.next()) {
                throw new AssertionError("Lost report was not persisted");
            }
            return new StoredReport(
                    result.getObject("user_id", UUID.class),
                    result.getObject("id", UUID.class),
                    result.getString("title"),
                    result.getString("description"),
                    result.getString("post_type"),
                    result.getBoolean("is_safekeeping"),
                    result.getObject("approx_age", Integer.class),
                    result.getString("age_unit"),
                    result.getString("photo"),
                    result.getString("photo_public_id"),
                    result.getObject("location_id", UUID.class),
                    result.getObject("persisted_location_id", UUID.class),
                    result.getObject("created_date", OffsetDateTime.class).toInstant(),
                    result.getObject("last_update", OffsetDateTime.class).toInstant(),
                    result.getObject("lost_at", OffsetDateTime.class).toInstant(),
                    result.getBigDecimal("search_radius"),
                    result.getString("animal_type"),
                    result.getString("publication_status"),
                    result.getBigDecimal("latitude"),
                    result.getBigDecimal("longitude")
            );
        }
    }

    private List<UUID> storedReportIds() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT id FROM post ORDER BY created_date DESC, id DESC")) {
            java.util.ArrayList<UUID> ids = new java.util.ArrayList<>();
            while (result.next()) ids.add(result.getObject(1, UUID.class));
            return ids;
        }
    }

    private long countRows(String table) throws Exception {
        String sql = "SELECT count(*) FROM " + table;
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getLong(1);
        }
    }

    private String tokenFor(UUID userId) {
        JwtTokenIssuer issuer = new JwtTokenIssuer(
                SIGNING_KEY,
                "rastro-backend",
                Duration.ofMinutes(15),
                Clock.systemUTC()
        );
        return issuer.issueAccessToken(new User(
                new UserId(userId),
                "Adriana",
                "Elias",
                new Email(userId + "@example.com"),
                new PasswordHash("stored-password-hash"),
                null,
                Instant.now(),
                UserRole.USER,
                AccountStatus.ACTIVE
        ));
    }

    private String expiredTokenFor(UUID userId) {
        JwtTokenIssuer issuer = new JwtTokenIssuer(
                SIGNING_KEY,
                "rastro-backend",
                Duration.ofMinutes(15),
                Clock.fixed(Instant.parse("2020-01-01T00:00:00Z"), java.time.ZoneOffset.UTC)
        );
        return issuer.issueAccessToken(new User(
                new UserId(userId), "Adriana", "Elias", new Email(userId + "@example.com"),
                new PasswordHash("stored-password-hash"), null, Instant.parse("2019-01-01T00:00:00Z"),
                UserRole.USER, AccountStatus.ACTIVE
        ));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String validRequestWithAge(String approximateAge, String ageUnit) {
        return """
                {
                  "title": "Lost dog",
                  "description": "Brown dog with a blue collar",
                  "animalType": "DOG",
                  "lostAt": "2026-11-20T17:30:00Z",
                  "latitude": 41.387400,
                  "longitude": 2.168600,
                  "searchRadiusKm": 5.00,
                  "approxAge": %s,
                  "ageUnit": %s
                }
                """.formatted(approximateAge, jsonStringOrNull(ageUnit));
    }

    private String validRequestWithoutOptionals() {
        return """
                {
                  "title": "Lost dog",
                  "description": "Brown dog with a blue collar",
                  "animalType": "DOG",
                  "lostAt": "2026-11-20T17:30:00Z",
                  "latitude": 41.387400,
                  "longitude": 2.168600,
                  "searchRadiusKm": 5.00
                }
                """;
    }

    private String validUpdateRequest(
            String title,
            String description,
            String animalType,
            String lostAt,
            String latitude,
            String longitude,
            String searchRadius,
            String approxAge,
            String ageUnit,
            boolean ownerContactAllowed
    ) {
        return """
                {
                  "title": "%s",
                  "description": "%s",
                  "animalType": "%s",
                  "lostAt": "%s",
                  "latitude": %s,
                  "longitude": %s,
                  "searchRadiusKm": %s,
                  "approxAge": %s,
                  "ageUnit": %s,
                  "ownerContactAllowed": %s
                }
                """.formatted(title, description, animalType, lostAt, latitude, longitude, searchRadius,
                approxAge, jsonStringOrNull(ageUnit), ownerContactAllowed);
    }

    private String validMultipartUpdateRequest(String photoAction) {
        return validUpdateRequest("Lost dog", "Brown dog with a blue collar", "DOG",
                "2026-11-20T17:30:00Z", "41.387400", "2.168600", "5.00",
                "null", "null", false).replaceFirst("\\}$",
                ", \"photoAction\": \"" + photoAction + "\" }");
    }

    private MockMultipartFile reportPart(String value) {
        return reportPart(value, MediaType.APPLICATION_JSON_VALUE);
    }

    private MockMultipartFile reportPart(String value, String contentType) {
        return new MockMultipartFile("report", "", contentType,
                value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private byte[] pngBytes() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private String jsonStringOrNull(String value) {
        return "null".equals(value) ? "null" : "\"" + value + "\"";
    }

    private record StoredReport(
            UUID userId,
            UUID id,
            String title,
            String description,
            String postType,
            boolean safekeeping,
            Integer approxAge,
            String ageUnit,
            String photo,
            String photoPublicId,
            UUID locationId,
            UUID persistedLocationId,
            Instant createdDate,
            Instant lastUpdate,
            Instant lostAt,
            BigDecimal searchRadius,
            String animalType,
            String status,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
    }
}
