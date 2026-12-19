package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.dto.PublicReportRow;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import java.math.RoundingMode;
import java.util.UUID;

/** Mapping rules shared by public LOST and FOUND report responses. */
public final class PublicReportReadSupport {
    private PublicReportReadSupport() {}

    public static java.math.BigDecimal approximateCoordinate(java.math.BigDecimal coordinate) {
        return coordinate.setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean isOwner(PublicReportRow row, UUID viewerId) {
        return viewerId != null && viewerId.equals(row.ownerId());
    }

    public static Fields fields(PublicReportRow row, UUID viewerId) {
        return new Fields(row.id(), row.title(), row.description(), row.animalType(), row.approxAge(), row.ageUnit(),
                row.searchRadiusKm(), row.photoUrl(), row.status(), row.createdAt(),
                approximateCoordinate(row.latitude()), approximateCoordinate(row.longitude()), isOwner(row, viewerId));
    }

    public record Fields(UUID id, String title, String description, String animalType, Integer approxAge,
                         cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit ageUnit,
                         BigDecimal searchRadiusKm, String photoUrl, String status, Instant createdAt,
                         BigDecimal approximateLatitude, BigDecimal approximateLongitude, boolean isOwner) {}
}
