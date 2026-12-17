package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateFoundReportResponse(
        UUID id,
        String title,
        String description,
        String animalType,
        Instant foundAt,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal searchRadiusKm,
        Integer approxAge,
        AgeUnit ageUnit,
        boolean isSafekeeping,
        boolean ownerContactAllowed,
        String photoUrl,
        String status,
        Instant createdAt
) {
    public static CreateFoundReportResponse from(FoundReportResult result) {
        return new CreateFoundReportResponse(result.id(), result.title(), result.description(), result.animalType(),
                result.foundAt(), result.latitude(), result.longitude(), result.searchRadiusKm(), result.approxAge(),
                result.ageUnit(), result.isSafekeeping(), result.ownerContactAllowed(), result.photoUrl(),
                result.status(), result.createdAt());
    }
}
