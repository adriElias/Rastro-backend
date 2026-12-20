package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportImageCleanupServiceTest {
    @Mock private PostRepository posts;
    @Mock private ImageUploadService images;

    @Test
    void deletesOnlyUnreferencedManagedFoundImages() {
        UUID id = UUID.randomUUID();
        String publicId = ImagePublicId.forFoundReport(id).value();
        when(posts.existsByPhotoPublicId(publicId)).thenReturn(false);

        new ReportImageCleanupService(posts, images).cleanupIfUnreferenced(id, PostType.FOUND, publicId);

        verify(images).deleteObsolete(new ImagePublicId(publicId));
    }

    @Test
    void preservesReferencedExternalMalformedAndOtherTypeImages() {
        UUID id = UUID.randomUUID();
        String found = ImagePublicId.forFoundReport(id).value();
        when(posts.existsByPhotoPublicId(found)).thenReturn(true);
        ReportImageCleanupService cleanup = new ReportImageCleanupService(posts, images);
        cleanup.cleanupIfUnreferenced(id, PostType.FOUND, found);
        cleanup.cleanupIfUnreferenced(id, PostType.FOUND, "https://external.example/photo.jpg");
        cleanup.cleanupIfUnreferenced(id, PostType.FOUND, "rastro/found-reports/" + id + "/not-a-uuid");
        cleanup.cleanupIfUnreferenced(id, PostType.FOUND, ImagePublicId.forLostReport(id).value());
        verify(images, never()).deleteObsolete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void preservesManagedImageWhenReferenceVerificationFails() {
        UUID id = UUID.randomUUID();
        String publicId = ImagePublicId.forFoundReport(id).value();
        when(posts.existsByPhotoPublicId(publicId)).thenThrow(new IllegalStateException("database unavailable"));
        new ReportImageCleanupService(posts, images).cleanupIfUnreferenced(id, PostType.FOUND, publicId);
        verify(images, never()).deleteObsolete(org.mockito.ArgumentMatchers.any());
    }
}
