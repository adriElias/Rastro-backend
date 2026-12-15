package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EditLostReportResponse(
        UUID id,
        String title,
        String description,
        String animalType,
        Instant lostAt,
        @Schema(description = "Original report creation timestamp; read-only and not accepted by UPDATE")
        Instant createdAt,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal searchRadiusKm,
        Integer approxAge,
        AgeUnit ageUnit,
        String photoUrl,
        boolean ownerContactAllowed
) {
}
