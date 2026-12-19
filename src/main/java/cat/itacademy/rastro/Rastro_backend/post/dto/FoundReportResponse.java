package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FoundReportResponse(
        UUID id,
        String title,
        String description,
        String animalType,
        Instant foundAt,
        boolean isSafekeeping,
        Integer approxAge,
        AgeUnit ageUnit,
        BigDecimal searchRadiusKm,
        String photoUrl,
        String status,
        Instant createdAt,
        BigDecimal approximateLatitude,
        BigDecimal approximateLongitude,
        boolean isOwner
) {}
