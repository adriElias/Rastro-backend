package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.entity.AnimalTypeEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PublicationStatusEntity;
import cat.itacademy.rastro.Rastro_backend.post.repository.AnimalTypeRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PublicationStatusRepository;
import cat.itacademy.rastro.Rastro_backend.post.valueobject.ApproximateAge;
import cat.itacademy.rastro.Rastro_backend.post.valueobject.Coordinates;
import cat.itacademy.rastro.Rastro_backend.post.valueobject.SearchRadius;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class FoundReportService {
    private static final Logger LOGGER = LoggerFactory.getLogger(FoundReportService.class);
    private final AnimalTypeRepository animalTypeRepository;
    private final PublicationStatusRepository publicationStatusRepository;
    private final Clock clock;
    private final ImageUploadService imageUploadService;
    private final FoundReportPersistenceService persistenceService;

    public FoundReportService(AnimalTypeRepository animalTypeRepository,
                              PublicationStatusRepository publicationStatusRepository,
                              Clock clock, ImageUploadService imageUploadService,
                              FoundReportPersistenceService persistenceService) {
        this.animalTypeRepository = animalTypeRepository;
        this.publicationStatusRepository = publicationStatusRepository;
        this.clock = clock;
        this.imageUploadService = imageUploadService;
        this.persistenceService = persistenceService;
    }

    public FoundReportResult create(UUID userId, CreateFoundReportCommand command, String imageFilename,
                                    String imageContentType, byte[] imageBytes, boolean ownerContactAllowed) {
        Instant createdAt = clock.instant();
        validate(command, createdAt);
        String animalTypeTitle = command.animalType().trim().toUpperCase(Locale.ROOT);
        AnimalTypeEntity animalType = animalTypeRepository.findByTitle(animalTypeTitle)
                .orElseThrow(() -> invalid("animalType", "unsupported animal type"));
        PublicationStatusEntity status = publicationStatusRepository.findByTitle("ACTIVE")
                .orElseThrow(() -> new IllegalStateException("ACTIVE publication status is not configured"));

        String title = command.title().trim();
        String description = command.description().trim();
        UUID postId = UUID.randomUUID();
        UUID locationId = UUID.randomUUID();
        ImagePublicId imagePublicId = imageBytes == null ? null : ImagePublicId.forFoundReport(postId);
        StoredImage storedImage = imagePublicId == null ? null
                : imageUploadService.uploadWithPublicId(imagePublicId, imageFilename, imageContentType, imageBytes);
        String photoUrl = storedImage == null ? null : storedImage.secureUrl();
        String photoId = storedImage == null ? null : storedImage.publicId().value();
        FoundPersistenceAttempt attempt = new FoundPersistenceAttempt();
        try {
            return persistenceService.persist(userId, command, postId, locationId, title, description,
                    animalType.getId(), animalTypeTitle, status.getId(), status.getTitle(), createdAt,
                    photoUrl, photoId, ownerContactAllowed, attempt);
        } catch (RuntimeException failure) {
            if (imagePublicId == null) throw failure;
            if (attempt.status() == FoundPersistenceAttempt.Status.ROLLED_BACK
                    || attempt.status() == FoundPersistenceAttempt.Status.NOT_STARTED) {
                imageUploadService.delete(imagePublicId, failure);
                throw failure;
            }
            if (attempt.status() == FoundPersistenceAttempt.Status.COMMITTED && attempt.result() != null) {
                return attempt.result();
            }
            try {
                if (persistenceService.existsWithPhoto(postId, photoId) && attempt.result() != null) {
                    attempt.status(FoundPersistenceAttempt.Status.COMMITTED);
                    return attempt.result();
                }
            } catch (RuntimeException verificationFailure) {
                failure.addSuppressed(verificationFailure);
                LOGGER.error("Could not verify found report transaction for postId={} photoPublicId={}",
                        postId, photoId, verificationFailure);
            }
            LOGGER.error("Found report transaction outcome remains uncertain for postId={} photoPublicId={}",
                    postId, photoId, failure);
            throw new FoundReportCreationUncertainException(failure);
        }
    }

    void validate(CreateFoundReportCommand command, Instant createdAt) {
        Map<String, String> errors = new LinkedHashMap<>();
        requiredText(errors, "title", command.title());
        requiredText(errors, "description", command.description());
        requiredText(errors, "animalType", command.animalType());
        required(errors, "foundAt", command.foundAt());
        required(errors, "latitude", command.latitude());
        required(errors, "longitude", command.longitude());
        required(errors, "searchRadiusKm", command.searchRadiusKm());
        if (command.title() != null && command.title().trim().length() > 150) {
            errors.put("title", "must not exceed 150 characters");
        }
        if (command.foundAt() != null && command.foundAt().isAfter(createdAt)) {
            errors.put("foundAt", "must not be after the report creation time");
        }
        if (command.latitude() != null) add(errors, "latitude", Coordinates.latitudeError(command.latitude()));
        if (command.longitude() != null) add(errors, "longitude", Coordinates.longitudeError(command.longitude()));
        if (command.searchRadiusKm() != null) add(errors, "searchRadiusKm", SearchRadius.validationError(command.searchRadiusKm()));
        validateAge(command, errors);
        if (!errors.isEmpty()) throw new InvalidFoundReportException(errors);
    }

    private void validateAge(CreateFoundReportCommand command, Map<String, String> errors) {
        errors.putAll(ApproximateAge.validationErrors(command.approxAge(), command.ageUnit()));
    }

    private void requiredText(Map<String, String> errors, String field, String value) {
        if (value == null || value.isBlank()) errors.put(field, "must not be blank");
    }

    private void required(Map<String, String> errors, String field, Object value) {
        if (value == null) errors.put(field, "must not be null");
    }

    private void add(Map<String, String> errors, String field, String message) {
        if (message != null) errors.put(field, message);
    }

    private InvalidFoundReportException invalid(String field, String message) {
        return new InvalidFoundReportException(Map.of(field, message));
    }
}
