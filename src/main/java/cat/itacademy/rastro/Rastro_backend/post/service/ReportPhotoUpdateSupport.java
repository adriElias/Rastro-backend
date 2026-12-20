package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.dto.ReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;

import java.util.UUID;

/** Shared photo lifecycle operations for the type-specific LOST and FOUND update flows. */
public final class ReportPhotoUpdateSupport {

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
                                            ReportImageCleanupService cleanupService) {
        String previousPublicId = attempt.previousPhotoPublicId();
        if (action == ReportPhotoAction.KEEP || previousPublicId == null
                || previousPublicId.equals(replacementId == null ? null : replacementId.value())) return;
        cleanupService.cleanupIfUnreferenced(reportId, type, previousPublicId);
    }
}
