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
public class LostReportPersistenceService {

    private final PostRepository postRepository;
    private final LocationRepository locationRepository;

    public LostReportPersistenceService(
            PostRepository postRepository,
            LocationRepository locationRepository
    ) {
        this.postRepository = postRepository;
        this.locationRepository = locationRepository;
    }

    @Transactional
    public LostReportResult persist(
            UUID userId,
            CreateLostReportCommand command,
            UUID postId,
            UUID locationId,
            String title,
            String description,
            UUID animalTypeId,
            String animalTypeTitle,
            UUID statusId,
            String statusTitle,
            Instant createdAt,
            String photoUrl,
            String photoPublicId,
            PersistenceAttempt attempt
    ) {
        return persist(userId, command, postId, locationId, title, description, animalTypeId, animalTypeTitle,
                statusId, statusTitle, createdAt, photoUrl, photoPublicId, false, attempt);
    }

    @Transactional
    public LostReportResult persist(
            UUID userId,
            CreateLostReportCommand command,
            UUID postId,
            UUID locationId,
            String title,
            String description,
            UUID animalTypeId,
            String animalTypeTitle,
            UUID statusId,
            String statusTitle,
            Instant createdAt,
            String photoUrl,
            String photoPublicId,
            boolean ownerContactAllowed,
            PersistenceAttempt attempt
    ) {
        attempt.status(PersistenceAttempt.Status.ACTIVE);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Transaction synchronization is not active");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                attempt.status(PersistenceAttempt.Status.COMMITTED);
            }

            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    attempt.status(PersistenceAttempt.Status.ROLLED_BACK);
                } else if (status == STATUS_COMMITTED) {
                    attempt.status(PersistenceAttempt.Status.COMMITTED);
                }
            }
        });

        locationRepository.save(new LocationEntity(locationId, command.latitude(), command.longitude()));
        postRepository.save(new PostEntity(
                postId,
                userId,
                title,
                photoUrl,
                photoPublicId,
                description,
                animalTypeId,
                createdAt,
                createdAt,
                statusId,
                false,
                command.approxAge(),
                command.ageUnit(),
                PostType.LOST,
                locationId,
                command.searchRadiusKm(),
                command.lostAt(),
                ownerContactAllowed
        ));

        LostReportResult result = new LostReportResult(
                postId,
                title,
                description,
                animalTypeTitle,
                command.lostAt(),
                command.latitude(),
                command.longitude(),
                command.searchRadiusKm(),
                command.approxAge(),
                command.ageUnit(),
                photoUrl,
                statusTitle,
                createdAt
        );
        attempt.result(result);
        return result;
    }

    @Transactional(readOnly = true)
    public boolean existsWithPhoto(UUID postId, String photoPublicId) {
        return postRepository.existsByIdAndPhotoPublicId(postId, photoPublicId);
    }
}
