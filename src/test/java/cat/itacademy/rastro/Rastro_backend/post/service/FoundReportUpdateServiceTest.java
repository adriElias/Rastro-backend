package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.dto.ReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateFoundReportRequest;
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
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FoundReportUpdateServiceTest {
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID ID = UUID.randomUUID();
    private static final UUID LOCATION = UUID.randomUUID();
    private static final UUID ANIMAL = UUID.randomUUID();
    private static final UUID STATUS = UUID.randomUUID();
    private static final Instant CREATED = Instant.parse("2026-12-01T10:00:00Z");

    @Mock private PostRepository posts;
    @Mock private LocationRepository locations;
    @Mock private AnimalTypeRepository animals;
    @Mock private FoundReportService validator;
    @Mock private FoundReportUpdatePersistenceService persistence;
    @Mock private ImageUploadService images;
    private ReportImageCleanupService imageCleanup;
    private FoundReportUpdateService service;

    @BeforeEach
    void setUp() {
        imageCleanup = new ReportImageCleanupService(posts, images);
        service = new FoundReportUpdateService(posts, locations, animals, validator, persistence, images, imageCleanup);
    }

    @Test
    void returnsExactCoordinatesAndEditableFoundFieldsOnlyForOwnedFoundReport() {
        when(posts.findOwnedActiveReport(ID, OWNER, PostType.FOUND)).thenReturn(Optional.of(report()));
        when(locations.findById(LOCATION)).thenReturn(Optional.of(new LocationEntity(LOCATION,
                new BigDecimal("41.387401"), new BigDecimal("2.168601"))));
        when(animals.findById(ANIMAL)).thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL, "DOG")));
        var edit = service.getForEdit(ID, OWNER);
        assertEquals(new BigDecimal("41.387401"), edit.latitude());
        assertEquals(new BigDecimal("2.168601"), edit.longitude());
        assertEquals(CREATED, edit.createdAt());
        assertEquals(true, edit.isSafekeeping());
        verify(posts).findOwnedActiveReport(ID, OWNER, PostType.FOUND);
    }

    @Test
    void rejectsFutureFoundDateBeforeUploadingOrPersisting() {
        when(posts.findOwnedActiveReport(ID, OWNER, PostType.FOUND)).thenReturn(Optional.of(report()));
        UpdateFoundReportRequest request = request(ReportPhotoAction.KEEP,
                Instant.parse("2026-12-01T10:00:01Z"));
        // The real FOUND validator enforces the creation-time boundary; use a minimal throwing validator here.
        org.mockito.Mockito.doAnswer(invocation -> {
            throw new InvalidFoundReportException(java.util.Map.of("foundAt", "must not be after the report creation time"));
        }).when(validator).validate(any(CreateFoundReportCommand.class), eq(CREATED));
        assertThrows(InvalidFoundReportException.class, () -> service.update(ID, OWNER, request, null, null, null));
        verify(persistence, never()).update(any(), any(), any(), any(), any());
        verify(images, never()).uploadWithPublicId(any(), any(), any(), any());
    }

    @Test
    void stagesReplacementUnderUniqueFoundReportNamespaceAndPersistsIt() {
        when(posts.findOwnedActiveReport(ID, OWNER, PostType.FOUND)).thenReturn(Optional.of(report()));
        when(animals.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL, "DOG")));
        StoredImage replacement = new StoredImage(
                ImagePublicId.forFoundReportImage(ID, UUID.randomUUID()), "https://res.cloudinary.com/demo/new.png");
        when(images.uploadWithPublicId(any(), eq("new.png"), eq("image/png"), any())).thenReturn(replacement);
        org.mockito.Mockito.doAnswer(invocation -> {
            UpdatePersistenceAttempt attempt = invocation.getArgument(4);
            attempt.status(UpdatePersistenceAttempt.Status.COMMITTED);
            attempt.previousPhoto(report().getPhoto(), report().getPhotoPublicId());
            return null;
        }).when(persistence).update(eq(ID), eq(OWNER), any(), eq(replacement), any());
        service.update(ID, OWNER, request(ReportPhotoAction.REPLACE, Instant.parse("2026-11-30T10:00:00Z")),
                "new.png", "image/png", new byte[]{1, 2, 3});
        verify(images).uploadWithPublicId(any(), eq("new.png"), eq("image/png"), any());
        verify(persistence).update(eq(ID), eq(OWNER), any(), eq(replacement), any());
    }

    @Test
    void compensatesReplacementAfterConfirmedRollback() {
        when(posts.findOwnedActiveReport(ID, OWNER, PostType.FOUND)).thenReturn(Optional.of(report()));
        when(animals.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL, "DOG")));
        StoredImage replacement = new StoredImage(ImagePublicId.forFoundReportImage(ID, UUID.randomUUID()),
                "https://res.cloudinary.com/demo/replacement.png");
        when(images.uploadWithPublicId(any(), eq("new.png"), eq("image/png"), any())).thenAnswer(invocation ->
                new StoredImage(invocation.getArgument(0), "https://res.cloudinary.com/demo/replacement.png"));
        doAnswer(invocation -> {
            UpdatePersistenceAttempt attempt = invocation.getArgument(4);
            attempt.status(UpdatePersistenceAttempt.Status.ROLLED_BACK);
            throw new IllegalStateException("confirmed rollback");
        }).when(persistence).update(eq(ID), eq(OWNER), any(), any(), any());

        assertThrows(IllegalStateException.class, () -> service.update(ID, OWNER,
                request(ReportPhotoAction.REPLACE, Instant.parse("2026-11-30T10:00:00Z")),
                "new.png", "image/png", new byte[]{1, 2, 3}));
        ArgumentCaptor<ImagePublicId> uploadedId = ArgumentCaptor.forClass(ImagePublicId.class);
        verify(images).uploadWithPublicId(uploadedId.capture(), eq("new.png"), eq("image/png"), any());
        verify(images).delete(eq(uploadedId.getValue()), any(Throwable.class));
        verify(images, never()).deleteObsolete(any());
    }

    @Test
    void leavesAllPotentiallyReferencedImagesAloneWhenPersistenceOutcomeIsUnknown() {
        when(posts.findOwnedActiveReport(ID, OWNER, PostType.FOUND)).thenReturn(Optional.of(report()));
        when(animals.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL, "DOG")));
        StoredImage replacement = new StoredImage(ImagePublicId.forFoundReportImage(ID, UUID.randomUUID()),
                "https://res.cloudinary.com/demo/replacement.png");
        when(images.uploadWithPublicId(any(), eq("new.png"), eq("image/png"), any())).thenReturn(replacement);
        doAnswer(invocation -> {
            UpdatePersistenceAttempt attempt = invocation.getArgument(4);
            attempt.status(UpdatePersistenceAttempt.Status.UNKNOWN);
            attempt.previousPhoto(report().getPhoto(), report().getPhotoPublicId());
            throw new IllegalStateException("unknown transaction completion");
        }).when(persistence).update(eq(ID), eq(OWNER), any(), eq(replacement), any());

        assertThrows(FoundReportUpdateUncertainException.class, () -> service.update(ID, OWNER,
                request(ReportPhotoAction.REPLACE, Instant.parse("2026-11-30T10:00:00Z")),
                "new.png", "image/png", new byte[]{1, 2, 3}));
        verify(images, never()).delete(any(), any(Throwable.class));
        verify(images, never()).deleteObsolete(any());
    }

    @Test
    void removesOnlyUnreferencedManagedFoundImagesAfterConfirmedCommit() {
        when(posts.findOwnedActiveReport(ID, OWNER, PostType.FOUND)).thenReturn(Optional.of(report()));
        when(animals.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL, "DOG")));
        when(posts.existsByPhotoPublicId("rastro/found-reports/" + ID)).thenReturn(false);
        doAnswer(invocation -> {
            UpdatePersistenceAttempt attempt = invocation.getArgument(4);
            attempt.status(UpdatePersistenceAttempt.Status.COMMITTED);
            attempt.previousPhoto(report().getPhoto(), report().getPhotoPublicId());
            return null;
        }).when(persistence).update(eq(ID), eq(OWNER), any(), eq(null), any());

        service.update(ID, OWNER, request(ReportPhotoAction.REMOVE, Instant.parse("2026-11-30T10:00:00Z")),
                null, null, null);
        verify(images).deleteObsolete(new ImagePublicId("rastro/found-reports/" + ID));
    }

    private PostEntity report() {
        return new PostEntity(ID, OWNER, "Found dog", "https://res.cloudinary.com/demo/old.png",
                "rastro/found-reports/" + ID, "Brown coat", ANIMAL, CREATED, CREATED, STATUS, true,
                2, cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit.YEARS, PostType.FOUND, LOCATION,
                new BigDecimal("5.00"), null, true);
    }

    private UpdateFoundReportRequest request(ReportPhotoAction action, Instant foundAt) {
        return new UpdateFoundReportRequest("Updated dog", "Brown coat", "DOG", foundAt,
                new BigDecimal("41.390000"), new BigDecimal("2.170000"), new BigDecimal("5.00"),
                2, cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit.YEARS, false, false, action);
    }

}
