package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.PostEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.LocationRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

@Service
public class LostReportDeletionPersistenceService {
    private final PostRepository postRepository;
    private final LocationRepository locationRepository;

    public LostReportDeletionPersistenceService(PostRepository postRepository, LocationRepository locationRepository) {
        this.postRepository = postRepository;
        this.locationRepository = locationRepository;
    }

    @Transactional
    public void delete(UUID reportId, UUID ownerId, DeletePersistenceAttempt attempt) {
        attempt.status(DeletePersistenceAttempt.Status.ACTIVE);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Transaction synchronization is not active");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                attempt.status(status == STATUS_COMMITTED ? DeletePersistenceAttempt.Status.COMMITTED
                        : status == STATUS_ROLLED_BACK ? DeletePersistenceAttempt.Status.ROLLED_BACK
                        : DeletePersistenceAttempt.Status.UNKNOWN);
            }
        });

        PostEntity report = postRepository.lockOwnedActiveReportForUpdate(reportId, ownerId, PostType.LOST)
                .orElseThrow(LostReportNotFoundException::new);
        if (postRepository.existsModerationHistory(reportId)) {
            throw new LostReportDeletionConflictException();
        }
        attempt.photoPublicId(report.getPhotoPublicId());
        UUID locationId = report.getLocationId();
        postRepository.delete(report);
        postRepository.flush();
        locationRepository.deleteById(locationId);
        locationRepository.flush();
    }
}
