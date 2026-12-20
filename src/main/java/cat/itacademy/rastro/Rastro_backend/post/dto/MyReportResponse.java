package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MyReportResponse(
        UUID id,
        PostType type,
        String title,
        String description,
        String animalType,
        Instant createdAt,
        String status,
        String photoUrl,
        BigDecimal searchRadiusKm,
        Integer approxAge,
        AgeUnit ageUnit,
        Instant lostAt,
        Instant foundAt,
        boolean isSafekeeping
) {
    public static MyReportResponse from(PublicReportRow row) {
        return new MyReportResponse(
                row.id(), row.type(), row.title(), row.description(), row.animalType(), row.createdAt(),
                row.status(), row.photoUrl(), row.searchRadiusKm(), row.approxAge(), row.ageUnit(),
                row.lostAt(), row.foundAt(), row.isSafekeeping()
        );
    }
}
