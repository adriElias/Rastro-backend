package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FoundReportResult(UUID id, String title, String description, String animalType, Instant foundAt,
                                BigDecimal latitude, BigDecimal longitude, BigDecimal searchRadiusKm,
                                Integer approxAge, AgeUnit ageUnit, boolean isSafekeeping,
                                boolean ownerContactAllowed, String photoUrl, String status, Instant createdAt) {}
