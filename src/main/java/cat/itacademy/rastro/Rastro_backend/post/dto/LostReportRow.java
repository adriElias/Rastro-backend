package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LostReportRow(
        UUID id,
        UUID ownerId,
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
        BigDecimal latitude,
        BigDecimal longitude
) {
}
