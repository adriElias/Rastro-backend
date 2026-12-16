package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.UUID;

@Service
public class LostReportDeletionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(LostReportDeletionService.class);
    private final LostReportDeletionPersistenceService persistenceService;
    private final PostRepository postRepository;
    private final ImageUploadService imageUploadService;

    public LostReportDeletionService(LostReportDeletionPersistenceService persistenceService,
                                     PostRepository postRepository, ImageUploadService imageUploadService) {
        this.persistenceService = persistenceService;
        this.postRepository = postRepository;
        this.imageUploadService = imageUploadService;
    }

    public void delete(UUID reportId, UUID ownerId) {
        DeletePersistenceAttempt attempt = new DeletePersistenceAttempt();
        try {
            persistenceService.delete(reportId, ownerId, attempt);
        } catch (LostReportDeletionConflictException | LostReportNotFoundException exception) {
            throw exception;
        } catch (RuntimeException failure) {
            if (isModerationConstraintViolation(failure)) {
                throw new LostReportDeletionConflictException();
            }
            if (attempt.status() == DeletePersistenceAttempt.Status.ROLLED_BACK
                    || attempt.status() == DeletePersistenceAttempt.Status.NOT_STARTED) {
                throw failure;
            }
            if (attempt.status() != DeletePersistenceAttempt.Status.COMMITTED
                    && !isReportDeleted(reportId)) {
                throw new LostReportDeletionUncertainException(failure);
            }
        }

        if (attempt.status() != DeletePersistenceAttempt.Status.COMMITTED && !isReportDeleted(reportId)) {
            throw new LostReportDeletionUncertainException(null);
        }
        cleanupPhoto(reportId, attempt.photoPublicId());
    }

    private boolean isReportDeleted(UUID reportId) {
        try {
            return !postRepository.existsById(reportId);
        } catch (RuntimeException verificationFailure) {
            return false;
        }
    }

    private boolean isModerationConstraintViolation(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof ConstraintViolationException constraintFailure
                    && "fk_moderation_post".equals(constraintFailure.getConstraintName())) {
                return true;
            }
            if (current instanceof SQLException sqlFailure
                    && sqlFailure.getMessage() != null
                    && sqlFailure.getMessage().contains("fk_moderation_post")) {
                return true;
            }
        }
        return failure instanceof DataIntegrityViolationException && failure.getMessage() != null
                && failure.getMessage().contains("fk_moderation_post");
    }

    private void cleanupPhoto(UUID reportId, String storedPublicId) {
        ImagePublicId managedId = managedPublicId(reportId, storedPublicId);
        if (managedId == null) return;
        try {
            if (!postRepository.existsByPhotoPublicId(storedPublicId)) {
                imageUploadService.deleteObsolete(managedId);
            }
        } catch (RuntimeException verificationFailure) {
            LOGGER.error("Unable to verify deleted report photograph reference reportId={} exceptionType={}",
                    reportId, verificationFailure.getClass().getSimpleName());
        }
    }

    private ImagePublicId managedPublicId(UUID reportId, String storedPublicId) {
        if (storedPublicId == null) return null;
        String reportPrefix = ImagePublicId.forLostReport(reportId).value();
        if (storedPublicId.equals(reportPrefix)) return new ImagePublicId(storedPublicId);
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
}
