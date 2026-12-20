package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.dto.ReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateLostReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.entity.AnimalTypeEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.LocationEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.AnimalTypeRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.LocationRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LostReportUpdateServiceTest {

    private static final UUID OWNER_ID = UUID.fromString("8b24cc18-f243-4dc6-a809-c755c28d61a4");
    private static final UUID REPORT_ID = UUID.fromString("5d0ca7a1-8101-4f4b-82a4-60edfc99ec43");
    private static final UUID LOCATION_ID = UUID.fromString("6b832e9c-21f7-4321-9f22-8b2df26ff9ef");
    private static final UUID ANIMAL_TYPE_ID = UUID.fromString("24fbe91e-b69c-4c48-9a7e-6ccfb8f30e29");
    private static final UUID STATUS_ID = UUID.fromString("9de599c4-7a13-4e31-81c0-f73d2c8a9e49");
    private static final String OLD_PUBLIC_ID = "rastro/lost-reports/" + REPORT_ID;
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");

    @Mock private PostRepository postRepository;
    @Mock private LocationRepository locationRepository;
    @Mock private AnimalTypeRepository animalTypeRepository;
    @Mock private LostReportService validator;
    @Mock private LostReportUpdatePersistenceService persistenceService;
    @Mock private ImageUploadService imageUploadService;
    private ReportImageCleanupService imageCleanupService;

    private LostReportUpdateService service;
    private PostEntity storedReport;

    @BeforeEach
    void setUp() {
        imageCleanupService = new ReportImageCleanupService(postRepository, imageUploadService);
        service = new LostReportUpdateService(
                postRepository, locationRepository, animalTypeRepository, validator, persistenceService, imageUploadService,
                imageCleanupService
        );
        storedReport = new PostEntity(
                REPORT_ID, OWNER_ID, "Original title", "https://res.cloudinary.com/demo/old.png", OLD_PUBLIC_ID,
                "Original description", ANIMAL_TYPE_ID, CREATED_AT, CREATED_AT, STATUS_ID, false,
                null, null, PostType.LOST, LOCATION_ID,
                new BigDecimal("5.00"), Instant.parse("2026-11-20T10:00:00Z"), true
        );
        when(postRepository.findOwnedActiveReport(REPORT_ID, OWNER_ID, PostType.LOST))
                .thenReturn(Optional.of(storedReport));
        when(animalTypeRepository.findByTitle("DOG"))
                .thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL_TYPE_ID, "DOG")));
        when(locationRepository.findById(LOCATION_ID)).thenReturn(Optional.of(new LocationEntity(
                LOCATION_ID, new BigDecimal("41.387400"), new BigDecimal("2.168600")
        )));
        when(imageUploadService.uploadWithPublicId(any(ImagePublicId.class), any(), any(), any())).thenAnswer(invocation -> {
            ImagePublicId publicId = invocation.getArgument(0);
            return new StoredImage(publicId, "https://res.cloudinary.com/demo/" + publicId.value() + ".png");
        });
    }

    @Test
    void shouldNotDeleteUploadedOrPreviouslyReferencedPhotographsWhenUpdateOutcomeIsUncertain() {
        doAnswer(invocation -> {
            UpdatePersistenceAttempt attempt = invocation.getArgument(4);
            attempt.status(UpdatePersistenceAttempt.Status.UNKNOWN);
            attempt.previousPhoto(storedReport.getPhoto(), storedReport.getPhotoPublicId());
            throw new IllegalStateException("simulated unknown commit outcome");
        }).when(persistenceService).update(eq(REPORT_ID), eq(OWNER_ID), any(), any(), any());

        assertThrows(LostReportUpdateUncertainException.class, () -> service.update(
                REPORT_ID, OWNER_ID, request(ReportPhotoAction.REPLACE),
                "replacement.png", "image/png", new byte[]{1, 2, 3}
        ));

        ArgumentCaptor<ImagePublicId> uploadedPublicId = ArgumentCaptor.forClass(ImagePublicId.class);
        verify(imageUploadService).uploadWithPublicId(uploadedPublicId.capture(), eq("replacement.png"), eq("image/png"), any());
        assertNotEquals(OLD_PUBLIC_ID, uploadedPublicId.getValue().value());
        assertTrue(uploadedPublicId.getValue().value().startsWith("rastro/lost-reports/" + REPORT_ID + "/"));
        verify(imageUploadService, never()).delete(any(ImagePublicId.class), any(Throwable.class));
        verify(imageUploadService, never()).deleteObsolete(any(ImagePublicId.class));
        verify(persistenceService).update(eq(REPORT_ID), eq(OWNER_ID), any(), any(), any());
    }

    private UpdateLostReportRequest request(ReportPhotoAction photoAction) {
        return new UpdateLostReportRequest(
                "Changed title", "Changed description", "DOG", Instant.parse("2026-11-20T10:00:00Z"),
                new BigDecimal("41.390000"), new BigDecimal("2.170000"), new BigDecimal("5.00"),
                null, null, true, photoAction
        );
    }
}
