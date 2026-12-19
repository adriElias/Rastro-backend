package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class FoundReportUpdatePersistenceService {
    private final PostRepository postRepository;
    private final LocationRepository locationRepository;
    private final AnimalTypeRepository animalTypeRepository;
    private final FoundReportService validator;
    private final Clock clock;

    public FoundReportUpdatePersistenceService(PostRepository postRepository, LocationRepository locationRepository,
                                               AnimalTypeRepository animalTypeRepository, FoundReportService validator,
                                               Clock clock) {
        this.postRepository = postRepository;
        this.locationRepository = locationRepository;
        this.animalTypeRepository = animalTypeRepository;
        this.validator = validator;
        this.clock = clock;
    }

    @Transactional
    public void update(UUID id, UUID ownerId, UpdateFoundReportRequest request,
                       StoredImage replacementImage, UpdatePersistenceAttempt attempt) {
        attempt.status(UpdatePersistenceAttempt.Status.ACTIVE);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Transaction synchronization is not active");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) attempt.status(UpdatePersistenceAttempt.Status.COMMITTED);
                else if (status == STATUS_ROLLED_BACK) attempt.status(UpdatePersistenceAttempt.Status.ROLLED_BACK);
                else attempt.status(UpdatePersistenceAttempt.Status.UNKNOWN);
            }
        });

        PostEntity post = postRepository.lockOwnedActiveReportForUpdate(id, ownerId, PostType.FOUND)
                .orElseThrow(FoundReportNotFoundException::new);
        validateRequest(request, post, replacementImage);
        AnimalTypeEntity animalType = findAnimalType(request.animalType());
        LocationEntity location = locationRepository.findById(post.getLocationId())
                .orElseThrow(FoundReportNotFoundException::new);

        attempt.previousPhoto(post.getPhoto(), post.getPhotoPublicId());
        String photo = post.getPhoto();
        String publicId = post.getPhotoPublicId();
        if (request.photoAction() == ReportPhotoAction.REPLACE) {
            photo = replacementImage.secureUrl();
            publicId = replacementImage.publicId().value();
        } else if (request.photoAction() == ReportPhotoAction.REMOVE) {
            photo = null;
            publicId = null;
        }

        location.updateCoordinates(request.latitude(), request.longitude());
        post.updateFoundEditableFields(request.title().trim(), request.description().trim(), animalType.getId(),
                request.approxAge(), request.ageUnit(), request.searchRadiusKm(), request.foundAt(),
                request.isSafekeeping(), request.ownerContactAllowed(), clock.instant(), photo, publicId);
    }

    private void validateRequest(UpdateFoundReportRequest request, PostEntity post, StoredImage replacementImage) {
        if (request.isSafekeeping() == null) throw invalid("isSafekeeping", "must be explicitly provided as a boolean");
        if (request.ownerContactAllowed() == null) throw invalid("ownerContactAllowed", "must be explicitly provided as a boolean");
        if (request.photoAction() == null) throw invalid("photoAction", "must be KEEP, REPLACE or REMOVE");
        boolean replace = request.photoAction() == ReportPhotoAction.REPLACE;
        if (replace != (replacementImage != null)) throw invalid("photoAction", "does not match the supplied photograph");
        validator.validate(new CreateFoundReportCommand(request.title(), request.description(), request.animalType(),
                request.foundAt(), request.latitude(), request.longitude(), request.searchRadiusKm(),
                request.approxAge(), request.ageUnit(), request.isSafekeeping()), post.getCreatedDate());
        findAnimalType(request.animalType());
    }

    private AnimalTypeEntity findAnimalType(String value) {
        String title = value.trim().toUpperCase(Locale.ROOT);
        return animalTypeRepository.findByTitle(title)
                .orElseThrow(() -> invalid("animalType", "unsupported animal type"));
    }

    private InvalidFoundReportException invalid(String field, String message) {
        return new InvalidFoundReportException(Map.of(field, message));
    }
}
