package cat.itacademy.rastro.Rastro_backend.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CommunityMapReportResponse(
        UUID id,
        String type,
        String title,
        String animalType,
        Integer approxAge,
        String ageUnit,
        Instant reportDate,
        String photoUrl,
        @Schema(description = "Latitude rounded to two decimal places; an approximate reported location, not live animal GPS")
        BigDecimal approximateLatitude,
        @Schema(description = "Longitude rounded to two decimal places; an approximate reported location, not live animal GPS")
        BigDecimal approximateLongitude
) {}
