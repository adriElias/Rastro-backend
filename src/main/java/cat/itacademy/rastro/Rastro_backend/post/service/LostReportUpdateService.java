package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.dto.EditLostReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateLostReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.entity.AnimalTypeEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.LocationEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.AnimalTypeRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.LocationRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class LostReportUpdateService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LostReportUpdateService.class);

    private final PostRepository postRepository;
    private final LocationRepository locationRepository;
    private final AnimalTypeRepository animalTypeRepository;
    private final LostReportService validator;
    private final LostReportUpdatePersistenceService persistenceService;
    private final ImageUploadService imageUploadService;

    public LostReportUpdateService(
            PostRepository postRepository,
            LocationRepository locationRepository,
            AnimalTypeRepository animalTypeRepository,
            LostReportService validator,
            LostReportUpdatePersistenceService persistenceService,
            ImageUploadService imageUploadService
    ) {
        this.postRepository = postRepository;
        this.locationRepository = locationRepository;
        this.animalTypeRepository = animalTypeRepository;
        this.validator = validator;
        this.persistenceService = persistenceService;
        this.imageUploadService = imageUploadService;
    }

    @Transactional(readOnly = true)
    public EditLostReportResponse getForEdit(UUID id, UUID ownerId) {
        PostEntity post = postRepository.findOwnedActiveReport(id, ownerId, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        LocationEntity location = locationRepository.findById(post.getLocationId())
                .orElseThrow(LostReportNotFoundException::new);
        AnimalTypeEntity animalType = animalTypeRepository.findById(post.getAnimalTypeId())
                .orElseThrow(LostReportNotFoundException::new);
        return new EditLostReportResponse(
                post.getId(), post.getTitle(), post.getDescription(), animalType.getTitle(),
                post.getLostAt(), post.getCreatedDate(),
                location.getLatitude(), location.getLongitude(), post.getSearchRadius(),
                post.getApproxAge(), post.getAgeUnit(), post.getPhoto(), post.isOwnerContactAllowed()
        );
    }

    public void update(UUID id, UUID ownerId, UpdateLostReportRequest request) {
        update(id, ownerId, request, null, null, null);
    }

    public void update(
            UUID id,
            UUID ownerId,
            UpdateLostReportRequest request,
            String photoFilename,
            String photoContentType,
            byte[] photoBytes
    ) {
        PostEntity current = postRepository.findOwnedActiveReport(id, ownerId, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        validateRequest(request, current, photoBytes != null);

        StoredImage replacementImage = null;
        ImagePublicId replacementPublicId = null;
        if (request.photoAction() == LostReportPhotoAction.REPLACE) {
            replacementPublicId = ImagePublicId.forLostReportImage(id, UUID.randomUUID());
            replacementImage = imageUploadService.uploadWithPublicId(
                    replacementPublicId, photoFilename, photoContentType, photoBytes
            );
        }

        UpdatePersistenceAttempt attempt = new UpdatePersistenceAttempt();
        try {
            persistenceService.update(id, ownerId, request, replacementImage, attempt);
        } catch (RuntimeException failure) {
            if (attempt.status() == UpdatePersistenceAttempt.Status.ROLLED_BACK
                    || attempt.status() == UpdatePersistenceAttempt.Status.NOT_STARTED) {
                if (replacementPublicId != null) imageUploadService.delete(replacementPublicId, failure);
                throw failure;
            }
            if (attempt.status() != UpdatePersistenceAttempt.Status.COMMITTED
                    && !isPersistedUpdate(id, ownerId, request, replacementImage, attempt)) {
                throw new LostReportUpdateUncertainException(failure);
            }
        }

        if (attempt.status() != UpdatePersistenceAttempt.Status.COMMITTED
                && !isPersistedUpdate(id, ownerId, request, replacementImage, attempt)) {
            throw new LostReportUpdateUncertainException(null);
        }

        cleanupObsoletePhoto(id, request.photoAction(), replacementPublicId, attempt.previousPhotoPublicId());
    }

    private void validateRequest(UpdateLostReportRequest request, PostEntity report, boolean hasPhoto) {
        if (request == null) throw new IllegalArgumentException("Update report JSON is required");
        if (request.ownerContactAllowed() == null) {
            throw new InvalidLostReportException(Map.of("ownerContactAllowed", "must be explicitly provided"));
        }
        if (request.photoAction() == null) {
            throw new InvalidLostReportException(Map.of("photoAction", "must be KEEP, REPLACE or REMOVE"));
        }
        switch (request.photoAction()) {
            case KEEP, REMOVE -> {
                if (hasPhoto) throw invalidPhotoAction(request.photoAction() + " does not allow a photo part");
            }
            case REPLACE -> {
                if (!hasPhoto) throw invalidPhotoAction("REPLACE requires exactly one photo part");
            }
        }

        validator.validate(command(request), report.getCreatedDate());
        findAnimalType(request.animalType());
    }

    private CreateLostReportCommand command(UpdateLostReportRequest request) {
        return new CreateLostReportCommand(
                request.title(), request.description(), request.animalType(), request.lostAt(),
                request.latitude(), request.longitude(), request.searchRadiusKm(),
                request.approxAge(), request.ageUnit()
        );
    }

    private AnimalTypeEntity findAnimalType(String value) {
        String title = value.trim().toUpperCase(Locale.ROOT);
        return animalTypeRepository.findByTitle(title)
                .orElseThrow(() -> new InvalidLostReportException(Map.of("animalType", "unsupported animal type")));
    }

    private boolean isPersistedUpdate(
            UUID id,
            UUID ownerId,
            UpdateLostReportRequest request,
            StoredImage replacementImage,
            UpdatePersistenceAttempt attempt
    ) {
        try {
            Optional<PostEntity> found = postRepository.findOwnedActiveReport(id, ownerId, PostType.LOST);
            if (found.isEmpty()) return false;
            PostEntity post = found.get();
            LocationEntity location = locationRepository.findById(post.getLocationId()).orElse(null);
            AnimalTypeEntity animalType = animalTypeRepository.findById(post.getAnimalTypeId()).orElse(null);
            if (location == null || animalType == null
                    || !post.getTitle().equals(request.title().trim())
                    || !post.getDescription().equals(request.description().trim())
                    || !animalType.getTitle().equalsIgnoreCase(request.animalType())
                    || !post.getLostAt().equals(request.lostAt())
                    || location.getLatitude().compareTo(request.latitude()) != 0
                    || location.getLongitude().compareTo(request.longitude()) != 0
                    || post.getSearchRadius().compareTo(request.searchRadiusKm()) != 0
                    || !java.util.Objects.equals(post.getApproxAge(), request.approxAge())
                    || post.getAgeUnit() != request.ageUnit()
                    || post.isOwnerContactAllowed() != request.ownerContactAllowed()) {
                return false;
            }
            if (request.photoAction() == LostReportPhotoAction.REPLACE) {
                return replacementImage != null
                        && replacementImage.publicId().value().equals(post.getPhotoPublicId())
                        && replacementImage.secureUrl().equals(post.getPhoto());
            }
            if (request.photoAction() == LostReportPhotoAction.REMOVE) {
                return post.getPhoto() == null && post.getPhotoPublicId() == null;
            }
            return java.util.Objects.equals(post.getPhoto(), attempt.previousPhotoUrl())
                    && java.util.Objects.equals(post.getPhotoPublicId(), attempt.previousPhotoPublicId());
        } catch (RuntimeException verificationFailure) {
            return false;
        }
    }

    private void cleanupObsoletePhoto(
            UUID reportId,
            LostReportPhotoAction photoAction,
            ImagePublicId replacementPublicId,
            String previousPublicId
    ) {
        if (photoAction == LostReportPhotoAction.KEEP || previousPublicId == null
                || previousPublicId.equals(replacementPublicId == null ? null : replacementPublicId.value())) {
            return;
        }
        ImagePublicId managedPublicId = managedPublicId(reportId, previousPublicId);
        if (managedPublicId == null) return;
        try {
            if (postRepository.existsByPhotoPublicId(previousPublicId)) return;
        } catch (RuntimeException verificationFailure) {
            LOGGER.error("Unable to verify obsolete report photograph reference reportId={} publicId={} exceptionType={}",
                    reportId, previousPublicId, verificationFailure.getClass().getSimpleName());
            return;
        }
        imageUploadService.deleteObsolete(managedPublicId);
    }

    private ImagePublicId managedPublicId(UUID reportId, String storedPublicId) {
        String reportPrefix = ImagePublicId.forLostReport(reportId).value();
        if (reportPrefix.equals(storedPublicId)) return new ImagePublicId(storedPublicId);
        String imagePrefix = reportPrefix + "/";
        if (!storedPublicId.startsWith(imagePrefix)) return null;
        String imageId = storedPublicId.substring(imagePrefix.length());
        try {
            UUID parsed = UUID.fromString(imageId);
            return parsed.toString().equals(imageId) ? new ImagePublicId(storedPublicId) : null;
        } catch (IllegalArgumentException invalidId) {
            return null;
        }
    }

    private InvalidLostReportException invalidPhotoAction(String message) {
        return new InvalidLostReportException(Map.of("photoAction", message));
    }
}
