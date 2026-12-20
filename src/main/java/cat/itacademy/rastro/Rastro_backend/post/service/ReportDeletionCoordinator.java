package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.UUID;

@Service
public class ReportDeletionCoordinator {
    private final ReportDeletionPersistenceService persistence;
    private final PostRepository postRepository;
    private final ReportImageCleanupService imageCleanup;

    public ReportDeletionCoordinator(ReportDeletionPersistenceService persistence, PostRepository postRepository,
                                     ReportImageCleanupService imageCleanup) {
        this.persistence = persistence;
        this.postRepository = postRepository;
        this.imageCleanup = imageCleanup;
    }

    public void delete(UUID reportId, UUID ownerId, PostType type) {
        DeletePersistenceAttempt attempt = new DeletePersistenceAttempt();
        try {
            persistence.delete(reportId, ownerId, type, attempt);
        } catch (ReportDeletionNotFoundException | ReportDeletionConflictException exception) {
            throw exception;
        } catch (RuntimeException failure) {
            if (isModerationConstraintViolation(failure)) throw new ReportDeletionConflictException();
            if (attempt.status() == DeletePersistenceAttempt.Status.ROLLED_BACK
                    || attempt.status() == DeletePersistenceAttempt.Status.NOT_STARTED) throw failure;
            if (attempt.status() != DeletePersistenceAttempt.Status.COMMITTED && !isReportDeleted(reportId)) {
                throw new ReportDeletionUncertainException(failure);
            }
        }
        if (attempt.status() != DeletePersistenceAttempt.Status.COMMITTED && !isReportDeleted(reportId)) {
            throw new ReportDeletionUncertainException(null);
        }
        imageCleanup.cleanupIfUnreferenced(reportId, type, attempt.photoPublicId());
    }

    private boolean isReportDeleted(UUID reportId) {
        try {
            return !postRepository.existsById(reportId);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean isModerationConstraintViolation(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof ConstraintViolationException violation
                    && "fk_moderation_post".equals(violation.getConstraintName())) return true;
            if (current instanceof SQLException sql && sql.getMessage() != null
                    && sql.getMessage().contains("fk_moderation_post")) return true;
        }
        return failure instanceof DataIntegrityViolationException && failure.getMessage() != null
                && failure.getMessage().contains("fk_moderation_post");
    }
}
