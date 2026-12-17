package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.LocationEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.LocationRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.UUID;

@Service
public class FoundReportPersistenceService {
    private final PostRepository postRepository;
    private final LocationRepository locationRepository;

    public FoundReportPersistenceService(PostRepository postRepository, LocationRepository locationRepository) {
        this.postRepository = postRepository;
        this.locationRepository = locationRepository;
    }

    @Transactional
    public FoundReportResult persist(UUID userId, CreateFoundReportCommand command, UUID postId, UUID locationId,
                                     String title, String description, UUID animalTypeId, String animalTypeTitle,
                                     UUID statusId, String statusTitle, Instant createdAt, String photoUrl,
                                     String photoPublicId, boolean ownerContactAllowed, FoundPersistenceAttempt attempt) {
        attempt.status(FoundPersistenceAttempt.Status.ACTIVE);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Transaction synchronization is not active");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() { attempt.status(FoundPersistenceAttempt.Status.COMMITTED); }
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) attempt.status(FoundPersistenceAttempt.Status.ROLLED_BACK);
                else if (status == STATUS_COMMITTED) attempt.status(FoundPersistenceAttempt.Status.COMMITTED);
            }
        });

        locationRepository.save(new LocationEntity(locationId, command.latitude(), command.longitude()));
        PostEntity post = new PostEntity(postId, userId, title, photoUrl, photoPublicId, description,
                animalTypeId, createdAt, createdAt, statusId, command.isSafekeeping(), command.approxAge(),
                command.ageUnit(), PostType.FOUND, locationId, command.searchRadiusKm(), null, ownerContactAllowed);
        post.setFoundAt(command.foundAt());
        postRepository.save(post);

        FoundReportResult result = new FoundReportResult(postId, title, description, animalTypeTitle,
                command.foundAt(), command.latitude(), command.longitude(), command.searchRadiusKm(),
                command.approxAge(), command.ageUnit(), command.isSafekeeping(), ownerContactAllowed,
                photoUrl, statusTitle, createdAt);
        attempt.result(result);
        return result;
    }

    @Transactional(readOnly = true)
    public boolean existsWithPhoto(UUID postId, String photoPublicId) {
        return postRepository.existsByIdAndPhotoPublicId(postId, photoPublicId);
    }
}
