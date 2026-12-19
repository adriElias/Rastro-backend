package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.dto.ReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/** Shared photo lifecycle operations for the type-specific LOST and FOUND update flows. */
public final class ReportPhotoUpdateSupport {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReportPhotoUpdateSupport.class);

    private ReportPhotoUpdateSupport() {}

    public static ImagePublicId replacementId(PostType type, UUID reportId) {
        UUID imageId = UUID.randomUUID();
        return type == PostType.FOUND
                ? ImagePublicId.forFoundReportImage(reportId, imageId)
                : ImagePublicId.forLostReportImage(reportId, imageId);
    }

    public static void compensateConfirmedRollback(UpdatePersistenceAttempt attempt,
                                                     ImagePublicId replacementId,
                                                     ImageUploadService imageUploadService,
                                                     RuntimeException failure) {
        if (replacementId != null && (attempt.status() == UpdatePersistenceAttempt.Status.ROLLED_BACK
                || attempt.status() == UpdatePersistenceAttempt.Status.NOT_STARTED)) {
            imageUploadService.delete(replacementId, failure);
        }
    }

    public static void cleanupObsoletePhoto(UUID reportId, PostType type, ReportPhotoAction action,
                                            ImagePublicId replacementId, UpdatePersistenceAttempt attempt,
                                            PostRepository postRepository, ImageUploadService imageUploadService) {
        String previousPublicId = attempt.previousPhotoPublicId();
        if (action == ReportPhotoAction.KEEP || previousPublicId == null
                || previousPublicId.equals(replacementId == null ? null : replacementId.value())) return;
        ImagePublicId managed = ImagePublicId.managedReportImage(type, reportId, previousPublicId);
        if (managed == null) return;
        try {
            if (postRepository.existsByPhotoPublicId(previousPublicId)) return;
        } catch (RuntimeException verificationFailure) {
            LOGGER.error("Unable to verify obsolete report photograph reference reportId={} type={} exceptionType={}",
                    reportId, type, verificationFailure.getClass().getSimpleName());
            return;
        }
        imageUploadService.deleteObsolete(managed);
    }
}
