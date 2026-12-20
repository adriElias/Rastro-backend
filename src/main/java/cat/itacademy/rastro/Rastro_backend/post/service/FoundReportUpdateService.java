package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.dto.EditFoundReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.ReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateFoundReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.entity.AnimalTypeEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.LocationEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.AnimalTypeRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.LocationRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class FoundReportUpdateService {
    private final PostRepository postRepository;
    private final LocationRepository locationRepository;
    private final AnimalTypeRepository animalTypeRepository;
    private final FoundReportService validator;
    private final FoundReportUpdatePersistenceService persistenceService;
    private final ImageUploadService imageUploadService;
    private final ReportImageCleanupService imageCleanupService;

    public FoundReportUpdateService(PostRepository postRepository, LocationRepository locationRepository,
                                    AnimalTypeRepository animalTypeRepository, FoundReportService validator,
                                    FoundReportUpdatePersistenceService persistenceService,
                                    ImageUploadService imageUploadService, ReportImageCleanupService imageCleanupService) {
        this.postRepository = postRepository;
        this.locationRepository = locationRepository;
        this.animalTypeRepository = animalTypeRepository;
        this.validator = validator;
        this.persistenceService = persistenceService;
        this.imageUploadService = imageUploadService;
        this.imageCleanupService = imageCleanupService;
    }

    @Transactional(readOnly = true)
    public EditFoundReportResponse getForEdit(UUID id, UUID ownerId) {
        PostEntity post = postRepository.findOwnedActiveReport(id, ownerId, PostType.FOUND)
                .orElseThrow(FoundReportNotFoundException::new);
        LocationEntity location = locationRepository.findById(post.getLocationId())
                .orElseThrow(FoundReportNotFoundException::new);
        AnimalTypeEntity animalType = animalTypeRepository.findById(post.getAnimalTypeId())
                .orElseThrow(FoundReportNotFoundException::new);
        return new EditFoundReportResponse(post.getId(), post.getTitle(), post.getDescription(), animalType.getTitle(),
                post.getFoundAt(), post.getCreatedDate(), location.getLatitude(), location.getLongitude(),
                post.getSearchRadius(), post.getApproxAge(), post.getAgeUnit(), post.isSafekeeping(),
                post.getPhoto(), post.isOwnerContactAllowed());
    }

    public void update(UUID id, UUID ownerId, UpdateFoundReportRequest request,
                       String filename, String contentType, byte[] imageBytes) {
        PostEntity current = postRepository.findOwnedActiveReport(id, ownerId, PostType.FOUND)
                .orElseThrow(FoundReportNotFoundException::new);
        validateRequest(request, current, imageBytes != null);

        ImagePublicId replacementPublicId = null;
        StoredImage replacementImage = null;
        if (request.photoAction() == ReportPhotoAction.REPLACE) {
            replacementPublicId = ReportPhotoUpdateSupport.replacementId(PostType.FOUND, id);
            replacementImage = imageUploadService.uploadWithPublicId(replacementPublicId, filename, contentType, imageBytes);
        }

        UpdatePersistenceAttempt attempt = new UpdatePersistenceAttempt();
        try {
            persistenceService.update(id, ownerId, request, replacementImage, attempt);
        } catch (RuntimeException failure) {
            if (attempt.status() == UpdatePersistenceAttempt.Status.ROLLED_BACK
                    || attempt.status() == UpdatePersistenceAttempt.Status.NOT_STARTED) {
                ReportPhotoUpdateSupport.compensateConfirmedRollback(attempt, replacementPublicId, imageUploadService, failure);
                throw failure;
            }
            if (attempt.status() != UpdatePersistenceAttempt.Status.COMMITTED
                    && !isPersistedUpdate(id, ownerId, request, replacementImage, attempt)) {
                throw new FoundReportUpdateUncertainException(failure);
            }
        }
        if (attempt.status() != UpdatePersistenceAttempt.Status.COMMITTED
                && !isPersistedUpdate(id, ownerId, request, replacementImage, attempt)) {
            throw new FoundReportUpdateUncertainException(null);
        }
        ReportPhotoUpdateSupport.cleanupObsoletePhoto(id, PostType.FOUND, request.photoAction(), replacementPublicId,
                attempt, imageCleanupService);
    }

    private void validateRequest(UpdateFoundReportRequest request, PostEntity report, boolean hasPhoto) {
        if (request == null) throw new IllegalArgumentException("Update report JSON is required");
        if (request.isSafekeeping() == null) throw invalid("isSafekeeping", "must be explicitly provided");
        if (request.ownerContactAllowed() == null) throw invalid("ownerContactAllowed", "must be explicitly provided");
        if (request.photoAction() == null) throw invalid("photoAction", "must be KEEP, REPLACE or REMOVE");
        if ((request.photoAction() == ReportPhotoAction.REPLACE) != hasPhoto) {
            throw invalid("photoAction", "does not match the supplied photograph");
        }
        validator.validate(command(request), report.getCreatedDate());
        findAnimalType(request.animalType());
    }

    private CreateFoundReportCommand command(UpdateFoundReportRequest request) {
        return new CreateFoundReportCommand(request.title(), request.description(), request.animalType(), request.foundAt(),
                request.latitude(), request.longitude(), request.searchRadiusKm(), request.approxAge(), request.ageUnit(),
                request.isSafekeeping());
    }

    private AnimalTypeEntity findAnimalType(String value) {
        String title = value.trim().toUpperCase(Locale.ROOT);
        return animalTypeRepository.findByTitle(title)
                .orElseThrow(() -> invalid("animalType", "unsupported animal type"));
    }

    private boolean isPersistedUpdate(UUID id, UUID ownerId, UpdateFoundReportRequest request,
                                      StoredImage replacementImage, UpdatePersistenceAttempt attempt) {
        try {
            Optional<PostEntity> found = postRepository.findOwnedActiveReport(id, ownerId, PostType.FOUND);
            if (found.isEmpty()) return false;
            PostEntity post = found.get();
            LocationEntity location = locationRepository.findById(post.getLocationId()).orElse(null);
            AnimalTypeEntity animal = animalTypeRepository.findById(post.getAnimalTypeId()).orElse(null);
            if (location == null || animal == null
                    || !post.getTitle().equals(request.title().trim())
                    || !post.getDescription().equals(request.description().trim())
                    || !animal.getTitle().equalsIgnoreCase(request.animalType())
                    || !post.getFoundAt().equals(request.foundAt())
                    || location.getLatitude().compareTo(request.latitude()) != 0
                    || location.getLongitude().compareTo(request.longitude()) != 0
                    || post.getSearchRadius().compareTo(request.searchRadiusKm()) != 0
                    || !java.util.Objects.equals(post.getApproxAge(), request.approxAge())
                    || post.getAgeUnit() != request.ageUnit()
                    || post.isSafekeeping() != request.isSafekeeping()
                    || post.isOwnerContactAllowed() != request.ownerContactAllowed()) return false;
            if (request.photoAction() == ReportPhotoAction.REPLACE) {
                return replacementImage != null
                        && replacementImage.publicId().value().equals(post.getPhotoPublicId())
                        && replacementImage.secureUrl().equals(post.getPhoto());
            }
            if (request.photoAction() == ReportPhotoAction.REMOVE) {
                return post.getPhoto() == null && post.getPhotoPublicId() == null;
            }
            return java.util.Objects.equals(post.getPhoto(), attempt.previousPhotoUrl())
                    && java.util.Objects.equals(post.getPhotoPublicId(), attempt.previousPhotoPublicId());
        } catch (RuntimeException verificationFailure) {
            return false;
        }
    }

    private InvalidFoundReportException invalid(String field, String message) {
        return new InvalidFoundReportException(Map.of(field, message));
    }
}
