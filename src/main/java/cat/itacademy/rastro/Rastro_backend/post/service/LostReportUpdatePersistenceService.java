package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class LostReportUpdatePersistenceService {

    private final PostRepository postRepository;
    private final LocationRepository locationRepository;
    private final AnimalTypeRepository animalTypeRepository;
    private final LostReportService validator;
    private final java.time.Clock clock;

    public LostReportUpdatePersistenceService(
            PostRepository postRepository,
            LocationRepository locationRepository,
            AnimalTypeRepository animalTypeRepository,
            LostReportService validator,
            java.time.Clock clock
    ) {
        this.postRepository = postRepository;
        this.locationRepository = locationRepository;
        this.animalTypeRepository = animalTypeRepository;
        this.validator = validator;
        this.clock = clock;
    }

    @Transactional
    public void update(
            UUID id,
            UUID ownerId,
            UpdateLostReportRequest request,
            StoredImage replacementImage,
            UpdatePersistenceAttempt attempt
    ) {
        attempt.status(UpdatePersistenceAttempt.Status.ACTIVE);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Transaction synchronization is not active");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    attempt.status(UpdatePersistenceAttempt.Status.COMMITTED);
                } else if (status == STATUS_ROLLED_BACK) {
                    attempt.status(UpdatePersistenceAttempt.Status.ROLLED_BACK);
                } else {
                    attempt.status(UpdatePersistenceAttempt.Status.UNKNOWN);
                }
            }
        });

        PostEntity post = postRepository.lockOwnedActiveReportForUpdate(id, ownerId, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        validateRequest(request, post, replacementImage);
        AnimalTypeEntity animalType = findAnimalType(request.animalType());
        LocationEntity location = locationRepository.findById(post.getLocationId())
                .orElseThrow(LostReportNotFoundException::new);

        attempt.previousPhoto(post.getPhoto(), post.getPhotoPublicId());
        String updatedPhoto = post.getPhoto();
        String updatedPublicId = post.getPhotoPublicId();
        if (request.photoAction() == LostReportPhotoAction.REPLACE) {
            updatedPhoto = replacementImage.secureUrl();
            updatedPublicId = replacementImage.publicId().value();
        } else if (request.photoAction() == LostReportPhotoAction.REMOVE) {
            updatedPhoto = null;
            updatedPublicId = null;
        }

        java.time.Instant updatedAt = clock.instant();
        location.updateCoordinates(request.latitude(), request.longitude());
        post.updateEditableFields(
                request.title().trim(), request.description().trim(), animalType.getId(),
                request.approxAge(), request.ageUnit(), request.searchRadiusKm(), request.lostAt(),
                request.ownerContactAllowed(), updatedAt, updatedPhoto, updatedPublicId
        );
    }

    private void validateRequest(UpdateLostReportRequest request, PostEntity post, StoredImage replacementImage) {
        if (request.ownerContactAllowed() == null) {
            throw new InvalidLostReportException(Map.of("ownerContactAllowed", "must be explicitly provided"));
        }
        if (request.photoAction() == null) {
            throw new InvalidLostReportException(Map.of("photoAction", "must be KEEP, REPLACE or REMOVE"));
        }
        boolean replace = request.photoAction() == LostReportPhotoAction.REPLACE;
        if (replace != (replacementImage != null)) {
            throw new InvalidLostReportException(Map.of("photoAction", "does not match the supplied photograph"));
        }
        validator.validate(new CreateLostReportCommand(
                request.title(), request.description(), request.animalType(), request.lostAt(),
                request.latitude(), request.longitude(), request.searchRadiusKm(),
                request.approxAge(), request.ageUnit()
        ), post.getCreatedDate());
        findAnimalType(request.animalType());
    }

    private AnimalTypeEntity findAnimalType(String value) {
        String title = value.trim().toUpperCase(Locale.ROOT);
        return animalTypeRepository.findByTitle(title)
                .orElseThrow(() -> new InvalidLostReportException(Map.of("animalType", "unsupported animal type")));
    }
}
