package cat.itacademy.rastro.Rastro_backend.post;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.mode=never",
        "JWT_SECRET=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "JWT_ISSUER=rastro-backend",
        "JWT_ACCESS_TOKEN_TTL_SECONDS=900"
})
@AutoConfigureMockMvc
class CommunityMapIntegrationTest {
    private static final UUID OWNER_ID = UUID.fromString("8b24cc18-f243-4dc6-a809-c755c28d61a4");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("community_map_test")
            .withUsername("rastro_integration")
            .withPassword("rastro_integration");

    @Autowired MockMvc mockMvc;
    @Autowired DataSource dataSource;

    @BeforeEach
    void clearData() throws Exception {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM moderation");
            statement.executeUpdate("DELETE FROM post");
            statement.executeUpdate("DELETE FROM location");
            statement.executeUpdate("DELETE FROM app_user");
            statement.executeUpdate("INSERT INTO app_user (id, name, last_name, email, password_hash) " +
                    "VALUES ('" + OWNER_ID + "', 'Adriana', 'Elias', 'community-map@example.com', 'hash')");
        }
    }

    @Test
    void returnsCombinedActivePublicReportsAnonymouslyWithNoStoreAndMinimalFields() throws Exception {
        UUID lost = insertReport("LOST", "ACTIVE", "41.385000", "2.170000", "2026-12-01T10:00:00Z", 3, "YEARS", "https://example.com/lost.jpg");
        UUID found = insertReport("FOUND", "ACTIVE", "41.394900", "2.169900", "2026-12-02T10:00:00Z", null, null, null);
        insertReport("LOST", "CLOSED", "41.390000", "2.170000", "2026-12-03T10:00:00Z", null, null, null);

        mockMvc.perform(mapRequest())
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.limitReached").value(false))
                .andExpect(jsonPath("$.reports.length()").value(2))
                .andExpect(jsonPath("$.reports[*].id", containsInAnyOrder(lost.toString(), found.toString())))
                .andExpect(jsonPath("$.reports[1].reportDate").value("2026-12-01T10:00:00Z"))
                .andExpect(jsonPath("$.reports[0].reportDate").value("2026-12-02T10:00:00Z"))
                .andExpect(jsonPath("$.reports[0].approxAge").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.reports[0].photoUrl").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.reports[*].ownerId").doesNotExist())
                .andExpect(jsonPath("$.reports[*].phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.reports[*].email").doesNotExist())
                .andExpect(jsonPath("$.reports[*].photoPublicId").doesNotExist())
                .andExpect(jsonPath("$.reports[*].locationId").doesNotExist())
                .andExpect(jsonPath("$.reports[*].ownerContactAllowed").doesNotExist())
                .andExpect(jsonPath("$.reports[*].searchRadiusKm").doesNotExist())
                .andExpect(jsonPath("$.reports[*].latitude").doesNotExist());
    }

    @Test
    void appliesOptionalTypeFiltersAndInclusiveApproximateBoundsInTheDatabase() throws Exception {
        UUID lost = insertReport("LOST", "ACTIVE", "41.385000", "2.165000", "2026-12-01T10:00:00Z", null, null, null);
        UUID found = insertReport("FOUND", "ACTIVE", "41.394900", "2.174900", "2026-12-02T10:00:00Z", null, null, null);
        insertReport("FOUND", "ACTIVE", "41.405100", "2.170000", "2026-12-03T10:00:00Z", null, null, null);

        mockMvc.perform(mapRequest().param("type", "LOST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[0].id").value(lost.toString()));
        mockMvc.perform(mapRequest().param("type", "FOUND"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[0].id").value(found.toString()));
        mockMvc.perform(mapRequest("2.17", "41.39", "2.18", "41.40"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[0].id").value(found.toString()));
    }

    @Test
    void returnsNoResultsForAnEmptyArea() throws Exception {
        mockMvc.perform(mapRequest())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports").isEmpty())
                .andExpect(jsonPath("$.limitReached").value(false));
    }

    @Test
    void validatesRequiredNumericAndGeographicalParameters() throws Exception {
        List<org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder> invalid = List.of(
                get("/api/v1/community-map/reports").param("south", "41").param("east", "3").param("north", "42"),
                mapRequest("west", "41.30", "2.20", "41.40"), mapRequest("NaN", "41.30", "2.20", "41.40"),
                mapRequest("Infinity", "41.30", "2.20", "41.40"),
                mapRequest("2.10", "-91", "2.20", "41.40"), mapRequest("2.10", "41.30", "2.20", "91"),
                mapRequest("-181", "41.30", "2.20", "41.40"), mapRequest("2.10", "41.30", "181", "41.40"),
                mapRequest("2.10", "42", "2.20", "42"), mapRequest("3", "41.30", "3", "41.40"),
                mapRequest("2.10", "41.30", "2.20", "43.31"), mapRequest("2.10", "41.30", "4.2", "41.40"),
                mapRequest().param("type", "REUNITED")
        );
        for (var request : invalid) {
            mockMvc.perform(request)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
    }

    @Test
    void returnsAtMostTwoHundredAndFlagsAdditionalMatchesInStableOrder() throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int index = 0; index < 201; index++) {
            ids.add(insertReport("LOST", "ACTIVE", "41.390000", "2.170000",
                    Instant.parse("2026-12-01T10:00:00Z").plusSeconds(index).toString(), null, null, null));
        }

        mockMvc.perform(mapRequest())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports.length()").value(200))
                .andExpect(jsonPath("$.limitReached").value(true))
                .andExpect(jsonPath("$.reports[0].id").value(ids.get(200).toString()))
                .andExpect(jsonPath("$.reports[199].id").value(ids.get(1).toString()));
    }

    @Test
    void doesNotFlagLimitWhenExactlyTwoHundredReportsMatch() throws Exception {
        for (int index = 0; index < 200; index++) {
            insertReport("LOST", "ACTIVE", "41.390000", "2.170000",
                    Instant.parse("2026-12-01T10:00:00Z").plusSeconds(index).toString(), null, null, null);
        }

        mockMvc.perform(mapRequest())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports.length()").value(200))
                .andExpect(jsonPath("$.limitReached").value(false));
    }

    @Test
    void usesTheSameHalfUpApproximationForPositiveNegativeAndMidpointCoordinates() throws Exception {
        assertEquals(new java.math.BigDecimal("41.39"),
                cat.itacademy.rastro.Rastro_backend.post.service.PublicReportReadSupport.approximateCoordinate(new java.math.BigDecimal("41.385")));
        assertEquals(new java.math.BigDecimal("-41.39"),
                cat.itacademy.rastro.Rastro_backend.post.service.PublicReportReadSupport.approximateCoordinate(new java.math.BigDecimal("-41.385")));
        UUID positive = insertReport("LOST", "ACTIVE", "41.385000", "2.165000", "2026-12-01T10:00:00Z", null, null, null);
        UUID negative = insertReport("FOUND", "ACTIVE", "-41.385000", "-2.165000", "2026-12-02T10:00:00Z", null, null, null);
        mockMvc.perform(mapRequest("2.16", "41.38", "2.18", "41.40"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[0].id").value(positive.toString()))
                .andExpect(jsonPath("$.reports[0].approximateLatitude").value(41.39))
                .andExpect(jsonPath("$.reports[0].approximateLongitude").value(2.17));
        mockMvc.perform(mapRequest("2.16", "41.38", "2.17", "41.39"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[0].id").value(positive.toString()));
        mockMvc.perform(mapRequest("-2.18", "-41.40", "-2.16", "-41.38"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[0].id").value(negative.toString()))
                .andExpect(jsonPath("$.reports[0].approximateLatitude").value(-41.39))
                .andExpect(jsonPath("$.reports[0].approximateLongitude").value(-2.17));
    }

    @Test
    void filtersOnPublicRoundedCoordinatesRatherThanExactStoredCoordinates() throws Exception {
        UUID report = insertReport("LOST", "ACTIVE", "41.394900", "2.174900", "2026-12-01T10:00:00Z", null, null, null);
        UUID overlapping = insertReport("FOUND", "ACTIVE", "41.391000", "2.171000", "2026-12-02T10:00:00Z", null, null, null);

        mockMvc.perform(mapRequest("2.17", "41.39", "2.171", "41.391"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reports[*].id").value(containsInAnyOrder(report.toString(), overlapping.toString())))
                .andExpect(jsonPath("$.reports[*].approximateLatitude").value(containsInAnyOrder(41.39, 41.39)))
                .andExpect(jsonPath("$.reports[*].approximateLongitude").value(containsInAnyOrder(2.17, 2.17)));
    }

    @Test
    void documentsThePublicMapContractAndApproximateLocationsInOpenApi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/community-map/reports'].get.parameters").isArray())
                .andExpect(jsonPath("$.paths['/api/v1/community-map/reports'].get.description",
                        org.hamcrest.Matchers.containsString("approximate")))
                .andExpect(jsonPath("$.paths['/api/v1/community-map/reports'].get.responses['400']").exists());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder mapRequest() {
        return mapRequest("2.10", "41.30", "2.20", "41.40");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder mapRequest(
            String west, String south, String east, String north) {
        return get("/api/v1/community-map/reports")
                .param("west", west).param("south", south).param("east", east).param("north", north);
    }

    private UUID insertReport(String type, String publicationStatus, String latitude, String longitude,
                              String reportDate, Integer approxAge, String ageUnit, String photoUrl) throws Exception {
        UUID id = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement location = connection.prepareStatement(
                    "INSERT INTO location (id, latitude, longitude) VALUES (?, ?, ?)")) {
                location.setObject(1, locationId);
                location.setBigDecimal(2, new java.math.BigDecimal(latitude));
                location.setBigDecimal(3, new java.math.BigDecimal(longitude));
                location.executeUpdate();
            }
            try (PreparedStatement post = connection.prepareStatement("""
                    INSERT INTO post (id, user_id, title, photo, description, animal_type_id, created_date,
                        last_update, publication_status_id, is_safekeeping, approx_age, age_unit, post_type,
                        location_id, search_radius, lost_at, found_at, owner_contact_allowed)
                    VALUES (?, ?, ?, ?, 'Private description',
                        (SELECT id FROM animal_type WHERE title = 'DOG'), CAST(? AS timestamptz), CAST(? AS timestamptz),
                        (SELECT id FROM publication_status WHERE title = ?), false, ?,
                        CAST(? AS age_unit_enum), CAST(? AS post_type_enum), ?, 5,
                        CASE WHEN ? = 'LOST' THEN CAST(? AS timestamptz) ELSE NULL END,
                        CASE WHEN ? = 'FOUND' THEN CAST(? AS timestamptz) ELSE NULL END, true)
                    """)) {
                Instant created = Instant.parse(reportDate);
                post.setObject(1, id);
                post.setObject(2, OWNER_ID);
                post.setString(3, type + " report " + id);
                post.setString(4, photoUrl);
                post.setString(5, created.toString());
                post.setString(6, created.toString());
                post.setString(7, publicationStatus);
                if (approxAge == null) post.setObject(8, null); else post.setInt(8, approxAge);
                post.setString(9, ageUnit);
                post.setString(10, type);
                post.setObject(11, locationId);
                post.setString(12, type);
                post.setString(13, created.toString());
                post.setString(14, type);
                post.setString(15, created.toString());
                post.executeUpdate();
            }
        }
        return id;
    }
}
