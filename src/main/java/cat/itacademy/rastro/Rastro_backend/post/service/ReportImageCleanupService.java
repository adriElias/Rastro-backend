package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ReportImageCleanupService {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReportImageCleanupService.class);
    private final PostRepository postRepository;
    private final ImageUploadService imageUploadService;

    public ReportImageCleanupService(PostRepository postRepository, ImageUploadService imageUploadService) {
        this.postRepository = postRepository;
        this.imageUploadService = imageUploadService;
    }

    public void cleanupIfUnreferenced(UUID reportId, PostType type, String storedPublicId) {
        ImagePublicId managed = ImagePublicId.managedReportImage(type, reportId, storedPublicId);
        if (managed == null) return;
        try {
            if (!postRepository.existsByPhotoPublicId(storedPublicId)) imageUploadService.deleteObsolete(managed);
        } catch (RuntimeException failure) {
            LOGGER.error("Unable to verify or clean report photograph reportId={} type={} exceptionType={}",
                    reportId, type, failure.getClass().getSimpleName());
        }
    }
}
