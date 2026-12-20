package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Internal projection for active public reports; never serialized directly. */
public record PublicReportRow(
        UUID id,
        PostType type,
        UUID ownerId,
        String title,
        String description,
        String animalType,
        Integer approxAge,
        AgeUnit ageUnit,
        Instant lostAt,
        Instant foundAt,
        BigDecimal searchRadiusKm,
        String photoUrl,
        String status,
        Instant createdAt,
        BigDecimal latitude,
        BigDecimal longitude,
        boolean isSafekeeping
) {}
