package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LostReportResponse(
        UUID id,
        String title,
        String description,
        String animalType,
        Integer approxAge,
        AgeUnit ageUnit,
        Instant lostAt,
        BigDecimal searchRadiusKm,
        String photoUrl,
        String status,
        Instant createdAt,
        @Schema(description = "Latitude rounded to two decimal places; an approximate public location, not the stored coordinate")
        BigDecimal approximateLatitude,
        @Schema(description = "Longitude rounded to two decimal places; an approximate public location, not the stored coordinate")
        BigDecimal approximateLongitude,
        boolean isOwner
) {
}
