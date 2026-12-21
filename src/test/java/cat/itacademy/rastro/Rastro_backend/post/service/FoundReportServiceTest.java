package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import cat.itacademy.rastro.Rastro_backend.post.entity.AnimalTypeEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PublicationStatusEntity;
import cat.itacademy.rastro.Rastro_backend.post.repository.AnimalTypeRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PublicationStatusRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FoundReportServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    @Mock private AnimalTypeRepository animalTypes;
    @Mock private PublicationStatusRepository statuses;
    @Mock private ImageUploadService images;
    @Mock private FoundReportPersistenceService persistence;
    private FoundReportService service;

    @BeforeEach
    void setUp() {
        service = new FoundReportService(animalTypes, statuses,
                Clock.fixed(NOW, ZoneOffset.UTC), images, persistence);
    }

    @Test
    void createsActiveFoundReportWithSightingsAndOptionalFields() {
        UUID userId = UUID.randomUUID();
        UUID animalId = UUID.randomUUID();
        UUID statusId = UUID.randomUUID();
        when(animalTypes.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(animalId, "DOG")));
        when(statuses.findByTitle("ACTIVE")).thenReturn(Optional.of(new PublicationStatusEntity(statusId, "ACTIVE")));
        when(persistence.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), eq(false), any()))
                .thenAnswer(invocation -> new FoundReportResult(UUID.randomUUID(), invocation.getArgument(4),
                        invocation.getArgument(5), invocation.getArgument(7),
                        invocation.<CreateFoundReportCommand>getArgument(1).foundAt(),
                        invocation.<CreateFoundReportCommand>getArgument(1).latitude(),
                        invocation.<CreateFoundReportCommand>getArgument(1).longitude(),
                        invocation.<CreateFoundReportCommand>getArgument(1).searchRadiusKm(), null, null,
                        false, false, null, "ACTIVE", NOW));

        FoundReportResult result = service.create(userId, validCommand(false), null, null, null, false);

        assertEquals("ACTIVE", result.status());
        assertFalse(result.isSafekeeping());
        assertEquals(new BigDecimal("41.387400"), result.latitude());
        verify(images, never()).uploadWithPublicId(any(ImagePublicId.class), any(), any(), any());
    }

    @Test
    void rejectsFutureFoundAtBeforeLookingUpOrUploading() {
        CreateFoundReportCommand command = new CreateFoundReportCommand("Found dog", "Description", "DOG",
                NOW.plusSeconds(1), new BigDecimal("41.3"), new BigDecimal("2.1"), BigDecimal.ONE,
                null, null, true);

        InvalidFoundReportException exception = assertThrows(InvalidFoundReportException.class,
                () -> service.create(UUID.randomUUID(), command, "photo.jpg", "image/jpeg", new byte[]{1}, true));

        assertEquals(Map.of("foundAt", "must not be after the report creation time"), exception.fieldErrors());
        verify(animalTypes, never()).findByTitle(any());
        verify(images, never()).uploadWithPublicId(any(ImagePublicId.class), any(), any(), any());
    }

    @Test
    void validatesSharedValueObjectRulesAndSafekeeping() {
        CreateFoundReportCommand command = new CreateFoundReportCommand("Found dog", "Description", "DOG",
                NOW.minusSeconds(1), new BigDecimal("91"), new BigDecimal("2.1234567"), new BigDecimal("50.001"),
                2, null, true);

        InvalidFoundReportException exception = assertThrows(InvalidFoundReportException.class,
                () -> service.validate(command, NOW));

        assertTrue(exception.fieldErrors().containsKey("latitude"));
        assertTrue(exception.fieldErrors().containsKey("longitude"));
        assertTrue(exception.fieldErrors().containsKey("searchRadiusKm"));
        assertTrue(exception.fieldErrors().containsKey("ageUnit"));
    }

    @Test
    void rejectsAgeAboveYearsLimitWithUnitSpecificFieldError() {
        CreateFoundReportCommand command = new CreateFoundReportCommand("Found dog", "Description", "DOG",
                NOW.minusSeconds(1), new BigDecimal("41.3"), new BigDecimal("2.1"), BigDecimal.ONE,
                41, AgeUnit.YEARS, true);

        InvalidFoundReportException exception = assertThrows(InvalidFoundReportException.class,
                () -> service.validate(command, NOW));

        assertEquals("Age must be a whole number between 1 and 40 years.",
                exception.fieldErrors().get("approxAge"));
    }

    @Test
    void acceptsSafekeepingAndContactConsentTrue() {
        when(animalTypes.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(UUID.randomUUID(), "DOG")));
        when(statuses.findByTitle("ACTIVE")).thenReturn(Optional.of(new PublicationStatusEntity(UUID.randomUUID(), "ACTIVE")));
        ArgumentCaptor<CreateFoundReportCommand> command = ArgumentCaptor.forClass(CreateFoundReportCommand.class);
        when(persistence.persist(any(), command.capture(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), eq(true), any()))
                .thenAnswer(invocation -> new FoundReportResult(UUID.randomUUID(), "Found dog", "Description", "DOG", NOW.minusSeconds(10),
                        new BigDecimal("41.387400"), new BigDecimal("2.168600"), new BigDecimal("5.00"),
                        2, AgeUnit.YEARS, true, true, null, "ACTIVE", NOW));

        FoundReportResult result = service.create(UUID.randomUUID(),
                new CreateFoundReportCommand("Found dog", "Description", "DOG", NOW.minusSeconds(10),
                        new BigDecimal("41.387400"), new BigDecimal("2.168600"), new BigDecimal("5.00"),
                        2, AgeUnit.YEARS, true), null, null, null, true);

        assertTrue(result.isSafekeeping());
        assertTrue(result.ownerContactAllowed());
        assertEquals(2, command.getValue().approxAge());
    }

    @Test
    void compensatesUploadedPhotoAfterConfirmedTransactionRollback() {
        UUID animalId = UUID.randomUUID();
        UUID statusId = UUID.randomUUID();
        when(animalTypes.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(animalId, "DOG")));
        when(statuses.findByTitle("ACTIVE")).thenReturn(Optional.of(new PublicationStatusEntity(statusId, "ACTIVE")));
        when(images.uploadWithPublicId(any(ImagePublicId.class), eq("found.png"), eq("image/png"), any()))
                .thenAnswer(invocation -> new StoredImage(invocation.getArgument(0), "https://res.cloudinary.com/demo/found.png"));
        when(persistence.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), eq(false), any()))
                .thenAnswer(invocation -> {
                    FoundPersistenceAttempt attempt = invocation.getArgument(14);
                    attempt.status(FoundPersistenceAttempt.Status.ROLLED_BACK);
                    throw new IllegalStateException("database rejected report");
                });

        assertThrows(IllegalStateException.class, () -> service.create(UUID.randomUUID(), validCommand(false),
                "found.png", "image/png", new byte[]{1, 2, 3}, false));

        verify(images).delete(any(ImagePublicId.class), any(IllegalStateException.class));
    }

    @Test
    void doesNotDeleteUploadedPhotoWhenPersistenceOutcomeIsUncertain() {
        when(animalTypes.findByTitle("DOG")).thenReturn(Optional.of(new AnimalTypeEntity(UUID.randomUUID(), "DOG")));
        when(statuses.findByTitle("ACTIVE")).thenReturn(Optional.of(new PublicationStatusEntity(UUID.randomUUID(), "ACTIVE")));
        when(images.uploadWithPublicId(any(ImagePublicId.class), eq("found.png"), eq("image/png"), any()))
                .thenAnswer(invocation -> new StoredImage(invocation.getArgument(0), "https://res.cloudinary.com/demo/found.png"));
        when(persistence.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), eq(false), any()))
                .thenAnswer(invocation -> {
                    FoundPersistenceAttempt attempt = invocation.getArgument(14);
                    attempt.status(FoundPersistenceAttempt.Status.ACTIVE);
                    throw new IllegalStateException("commit result unknown");
                });
        when(persistence.existsWithPhoto(any(), any())).thenReturn(false);

        assertThrows(FoundReportCreationUncertainException.class, () -> service.create(UUID.randomUUID(), validCommand(false),
                "found.png", "image/png", new byte[]{1, 2, 3}, false));

        verify(images, never()).delete(any(ImagePublicId.class), any());
    }

    private CreateFoundReportCommand validCommand(boolean safekeeping) {
        return new CreateFoundReportCommand(" Found dog ", " Description ", "DOG", NOW.minusSeconds(60),
                new BigDecimal("41.387400"), new BigDecimal("2.168600"), new BigDecimal("5.00"),
                null, null, safekeeping);
    }
}
