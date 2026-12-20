package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.entity.AnimalTypeEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import cat.itacademy.rastro.Rastro_backend.post.entity.PublicationStatusEntity;
import cat.itacademy.rastro.Rastro_backend.post.repository.AnimalTypeRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PublicationStatusRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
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
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LostReportServiceTest {

    private static final UUID USER_ID = UUID.fromString("8b24cc18-f243-4dc6-a809-c755c28d61a4");
    private static final UUID ANIMAL_TYPE_ID = UUID.fromString("0a33567f-b9c1-45ad-bd11-100984514e9e");
    private static final UUID STATUS_ID = UUID.fromString("a666a092-c49d-4d22-81c4-c15e1dd6ff4f");
    private static final Instant NOW = Instant.parse("2026-11-21T12:00:00Z");
    private static final byte[] PHOTO_BYTES = {1, 2, 3};

    @Mock private AnimalTypeRepository animalTypeRepository;
    @Mock private PublicationStatusRepository publicationStatusRepository;
    @Mock private ImageUploadService imageUploadService;
    @Mock private LostReportPersistenceService persistenceService;

    private LostReportService service;

    @BeforeEach
    void setUp() {
        service = new LostReportService(
                animalTypeRepository,
                publicationStatusRepository,
                Clock.fixed(NOW, ZoneOffset.UTC),
                imageUploadService,
                persistenceService
        );
    }

    @Test
    void shouldCreateLostReportWithoutPhoto() {
        stubLookups();
        LostReportResult expected = result(null);
        when(persistenceService.persist(any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), eq(null), eq(null), any())).thenReturn(expected);

        LostReportResult actual = service.create(USER_ID, validCommand());

        assertSame(expected, actual);
        assertNull(actual.photoUrl());
        verify(imageUploadService, never()).upload(any(), any(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(AgeUnit.class)
    void shouldPassEachSupportedAgeUnitToPersistence(AgeUnit ageUnit) {
        stubLookups();
        CreateLostReportCommand command = validCommand(2, ageUnit);
        when(persistenceService.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenAnswer(invocation -> result(null, 2, ageUnit));

        LostReportResult result = service.create(USER_ID, command);

        assertEquals(2, result.approxAge());
        assertEquals(ageUnit, result.ageUnit());
        ArgumentCaptor<CreateLostReportCommand> commandCaptor = ArgumentCaptor.forClass(CreateLostReportCommand.class);
        verify(persistenceService).persist(any(), commandCaptor.capture(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any());
        assertEquals(2, commandCaptor.getValue().approxAge());
        assertEquals(ageUnit, commandCaptor.getValue().ageUnit());
    }

    @Test
    void shouldUploadBeforePersistingAndStoreProviderMetadata() {
        stubLookups();
        stubSuccessfulUpload();
        when(persistenceService.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenAnswer(invocation -> result(invocation.getArgument(11)));

        LostReportResult result = createWithPhoto();

        assertTrue(result.photoUrl().startsWith("https://"));
        verify(imageUploadService).upload(any(), eq("pet.png"), eq("image/png"), any());
        ArgumentCaptor<String> publicId = ArgumentCaptor.forClass(String.class);
        verify(persistenceService).persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), publicId.capture(), any());
        assertTrue(publicId.getValue().startsWith("rastro/lost-reports/"));
    }

    @Test
    void shouldCompensateConfirmedRollback() {
        stubLookups();
        stubSuccessfulUpload();
        RuntimeException databaseFailure = new RuntimeException("database failure");
        when(persistenceService.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenAnswer(invocation -> {
            PersistenceAttempt attempt = invocation.getArgument(13);
            attempt.status(PersistenceAttempt.Status.ROLLED_BACK);
            throw databaseFailure;
        });

        assertSame(databaseFailure, assertThrows(RuntimeException.class, this::createWithPhoto));
        ArgumentCaptor<ImagePublicId> publicId = ArgumentCaptor.forClass(ImagePublicId.class);
        verify(imageUploadService).delete(publicId.capture(), eq(databaseFailure));
        assertTrue(publicId.getValue().value().startsWith("rastro/lost-reports/"));
    }

    @Test
    void shouldNotDeleteImageAfterConfirmedCommit() {
        stubLookups();
        stubSuccessfulUpload();
        when(persistenceService.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenAnswer(invocation -> {
            PersistenceAttempt attempt = invocation.getArgument(13);
            LostReportResult result = result("https://res.cloudinary.com/demo/image/upload/x.png");
            attempt.result(result);
            attempt.status(PersistenceAttempt.Status.COMMITTED);
            return result;
        });

        LostReportResult result = createWithPhoto();

        assertTrue(result.photoUrl().startsWith("https://"));
        verify(imageUploadService, never()).delete(any(), any());
    }

    @Test
    void shouldKeepImageWhenTransactionIsUnknownAndNoRowCanBeFound() {
        stubLookups();
        stubSuccessfulUpload();
        when(persistenceService.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenAnswer(invocation -> {
            PersistenceAttempt attempt = invocation.getArgument(13);
            attempt.status(PersistenceAttempt.Status.ACTIVE);
            throw new RuntimeException("commit outcome unknown");
        });
        when(persistenceService.existsWithPhoto(any(), any())).thenReturn(false);

        assertThrows(LostReportCreationUncertainException.class, this::createWithPhoto);

        verify(imageUploadService, never()).delete(any(), any());
    }

    @Test
    void shouldReturnCreatedResultWhenUnknownTransactionIsFoundPersisted() {
        stubLookups();
        stubSuccessfulUpload();
        when(persistenceService.persist(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenAnswer(invocation -> {
            PersistenceAttempt attempt = invocation.getArgument(13);
            attempt.status(PersistenceAttempt.Status.ACTIVE);
            attempt.result(result("https://res.cloudinary.com/demo/image/upload/x.png"));
            throw new RuntimeException("commit outcome unknown");
        });
        when(persistenceService.existsWithPhoto(any(), any())).thenReturn(true);

        LostReportResult result = createWithPhoto();

        assertTrue(result.photoUrl().startsWith("https://"));
        verify(imageUploadService, never()).delete(any(), any());
    }

    @Test
    void shouldRejectInvalidFieldsBeforeUploadingOrPersisting() {
        InvalidLostReportException exception = assertThrows(InvalidLostReportException.class,
                () -> service.create(USER_ID, new CreateLostReportCommand(
                        " ", null, null, null, null, null, null, null, null
                ), "pet.png", "image/png", PHOTO_BYTES));

        assertEquals(Map.of(
                "title", "must not be blank",
                "description", "must not be blank",
                "animalType", "must not be blank",
                "lostAt", "must not be null",
                "latitude", "must not be null",
                "longitude", "must not be null",
                "searchRadiusKm", "must not be null"
        ), exception.fieldErrors());
        verify(imageUploadService, never()).upload(any(), any(), any(), any());
        verify(persistenceService, never()).persist(any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any());
        verifyNoInteractions(animalTypeRepository, publicationStatusRepository);
    }

    @Test
    void shouldRejectLostAtAfterCreationTime() {
        assertValidationError(withLostAt(validCommand(), NOW.plusSeconds(1)), "lostAt");
    }

    @ParameterizedTest
    @MethodSource("invalidCoordinates")
    void shouldRejectCoordinatesOutsideRangeOrPrecision(BigDecimal latitude, BigDecimal longitude, String field) {
        assertValidationError(withCoordinates(validCommand(), latitude, longitude), field);
    }

    @ParameterizedTest
    @MethodSource("invalidSearchRadii")
    void shouldRejectInvalidSearchRadius(BigDecimal searchRadius) {
        assertValidationError(withSearchRadius(validCommand(), searchRadius), "searchRadiusKm");
    }

    @ParameterizedTest
    @MethodSource("invalidApproximateAges")
    void shouldRejectNonPositiveApproximateAge(Integer age) {
        assertValidationError(validCommand(age, AgeUnit.YEARS), "approxAge");
    }

    @Test
    void shouldRejectAgeAboveMonthsLimitWithUnitSpecificFieldError() {
        InvalidLostReportException exception = assertValidationError(validCommand(481, AgeUnit.MONTHS), "approxAge");

        assertEquals("Age must be a whole number between 1 and 480 months.",
                exception.fieldErrors().get("approxAge"));
    }

    @Test
    void shouldRejectApproximateAgeWithoutUnit() {
        InvalidLostReportException exception = assertValidationError(
                validCommand(3, null), "ageUnit"
        );
        assertEquals("must be provided together with approxAge", exception.fieldErrors().get("ageUnit"));
    }

    @Test
    void shouldRejectAgeUnitWithoutApproximateAge() {
        InvalidLostReportException exception = assertValidationError(
                validCommand(null, AgeUnit.MONTHS), "approxAge"
        );
        assertEquals("must be provided together with ageUnit", exception.fieldErrors().get("approxAge"));
    }

    @Test
    void shouldRejectTitleLongerThanDatabaseLimit() {
        assertValidationError(withTitle(validCommand(), "a".repeat(151)), "title");
    }

    @Test
    void shouldRejectUnknownAnimalTypeBeforeImageUploadOrPersistence() {
        when(animalTypeRepository.findByTitle("HORSE")).thenReturn(Optional.empty());

        InvalidLostReportException exception = assertThrows(InvalidLostReportException.class,
                () -> service.create(USER_ID, withAnimalType(validCommand(), " horse ")));

        assertEquals("unsupported animal type", exception.fieldErrors().get("animalType"));
        verifyNoInteractions(publicationStatusRepository, imageUploadService, persistenceService);
    }

    @Test
    void shouldNotPersistWhenActiveStatusIsMissing() {
        when(animalTypeRepository.findByTitle("DOG"))
                .thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL_TYPE_ID, "DOG")));
        when(publicationStatusRepository.findByTitle("ACTIVE")).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> service.create(USER_ID, validCommand()));

        verifyNoInteractions(imageUploadService, persistenceService);
    }

    private LostReportResult createWithPhoto() {
        return service.create(USER_ID, validCommand(), "pet.png", "image/png", PHOTO_BYTES.clone());
    }

    private void stubSuccessfulUpload() {
        when(imageUploadService.upload(any(), eq("pet.png"), eq("image/png"), any())).thenAnswer(invocation -> {
            UUID id = invocation.getArgument(0);
            ImagePublicId publicId = ImagePublicId.forLostReport(id);
            return new StoredImage(publicId,
                    "https://res.cloudinary.com/demo/image/upload/" + publicId.value() + ".png");
        });
    }

    private CreateLostReportCommand validCommand() {
        return validCommand(2, AgeUnit.MONTHS);
    }

    private CreateLostReportCommand validCommand(Integer approxAge, AgeUnit ageUnit) {
        return new CreateLostReportCommand(
                " Lost dog ", " Brown dog with a blue collar ", " dog ", NOW.minusSeconds(3600),
                new BigDecimal("41.387400"), new BigDecimal("2.168600"), new BigDecimal("5.00"), approxAge,
                ageUnit
        );
    }

    private InvalidLostReportException assertValidationError(CreateLostReportCommand command, String field) {
        InvalidLostReportException exception = assertThrows(InvalidLostReportException.class,
                () -> service.create(USER_ID, command));
        assertTrue(exception.fieldErrors().containsKey(field));
        verifyNoInteractions(animalTypeRepository, publicationStatusRepository, imageUploadService, persistenceService);
        return exception;
    }

    private CreateLostReportCommand withLostAt(CreateLostReportCommand command, Instant lostAt) {
        return copy(command, command.title(), command.animalType(), lostAt,
                command.latitude(), command.longitude(), command.searchRadiusKm());
    }

    private CreateLostReportCommand withCoordinates(
            CreateLostReportCommand command,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
        return copy(command, command.title(), command.animalType(), command.lostAt(),
                latitude, longitude, command.searchRadiusKm());
    }

    private CreateLostReportCommand withSearchRadius(CreateLostReportCommand command, BigDecimal radius) {
        return copy(command, command.title(), command.animalType(), command.lostAt(),
                command.latitude(), command.longitude(), radius);
    }

    private CreateLostReportCommand withTitle(CreateLostReportCommand command, String title) {
        return copy(command, title, command.animalType(), command.lostAt(),
                command.latitude(), command.longitude(), command.searchRadiusKm());
    }

    private CreateLostReportCommand withAnimalType(CreateLostReportCommand command, String animalType) {
        return copy(command, command.title(), animalType, command.lostAt(),
                command.latitude(), command.longitude(), command.searchRadiusKm());
    }

    private CreateLostReportCommand copy(
            CreateLostReportCommand command,
            String title,
            String animalType,
            Instant lostAt,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal searchRadius
    ) {
        return new CreateLostReportCommand(title, command.description(), animalType, lostAt, latitude, longitude,
                searchRadius, command.approxAge(), command.ageUnit());
    }

    private static Stream<Arguments> invalidCoordinates() {
        return Stream.of(
                Arguments.of(new BigDecimal("90.000001"), new BigDecimal("2.0"), "latitude"),
                Arguments.of(new BigDecimal("-90.000001"), new BigDecimal("2.0"), "latitude"),
                Arguments.of(new BigDecimal("41.0"), new BigDecimal("180.000001"), "longitude"),
                Arguments.of(new BigDecimal("41.0"), new BigDecimal("-180.000001"), "longitude"),
                Arguments.of(new BigDecimal("41.1234567"), new BigDecimal("2.0"), "latitude"),
                Arguments.of(new BigDecimal("41.0"), new BigDecimal("2.1234567"), "longitude")
        );
    }

    private static Stream<BigDecimal> invalidSearchRadii() {
        return Stream.of(BigDecimal.ZERO, new BigDecimal("-0.01"), new BigDecimal("50.01"),
                new BigDecimal("1.001"));
    }

    private static Stream<Integer> invalidApproximateAges() {
        return Stream.of(0, -1);
    }

    private void stubLookups() {
        when(animalTypeRepository.findByTitle("DOG"))
                .thenReturn(Optional.of(new AnimalTypeEntity(ANIMAL_TYPE_ID, "DOG")));
        when(publicationStatusRepository.findByTitle("ACTIVE"))
                .thenReturn(Optional.of(new PublicationStatusEntity(STATUS_ID, "ACTIVE")));
    }

    private LostReportResult result(String photoUrl) {
        return result(photoUrl, 2, AgeUnit.MONTHS);
    }

    private LostReportResult result(String photoUrl, Integer approxAge, AgeUnit ageUnit) {
        return new LostReportResult(UUID.randomUUID(), "Lost dog", "Brown dog with a blue collar", "DOG",
                NOW.minusSeconds(3600), new BigDecimal("41.387400"), new BigDecimal("2.168600"),
                new BigDecimal("5.00"), approxAge, ageUnit,
                photoUrl, "ACTIVE", NOW);
    }
}
