package cat.itacademy.rastro.Rastro_backend.post.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Minimal database projection for public community-map markers. */
public interface CommunityMapReportProjection {
    UUID getId();
    String getType();
    String getTitle();
    String getAnimalType();
    Integer getApproxAge();
    String getAgeUnit();
    Instant getReportDate();
    String getPhotoUrl();
    BigDecimal getApproximateLatitude();
    BigDecimal getApproximateLongitude();
}
