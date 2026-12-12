package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import cat.itacademy.rastro.Rastro_backend.post.entity.LocationEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostEntity;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.LocationRepository;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LostReportPersistenceServiceTest {

    private static final UUID USER_ID = UUID.fromString("8b24cc18-f243-4dc6-a809-c755c28d61a4");
    private static final UUID POST_ID = UUID.fromString("b0125ab5-b2fd-4ea9-a412-3b4e4662f0c9");
    private static final UUID LOCATION_ID = UUID.fromString("66a53ffb-baf0-42bd-a005-0a9871f2878d");
    private static final UUID ANIMAL_TYPE_ID = UUID.fromString("0a33567f-b9c1-45ad-bd11-100984514e9e");
    private static final UUID STATUS_ID = UUID.fromString("a666a092-c49d-4d22-81c4-c15e1dd6ff4f");
    private static final Instant CREATED_AT = Instant.parse("2026-11-21T12:00:00Z");
    private static final Instant LOST_AT = CREATED_AT.minusSeconds(3600);

    @Mock private PostRepository postRepository;
    @Mock private LocationRepository locationRepository;

    private LostReportPersistenceService service;

    @BeforeEach
    void setUp() {
        service = new LostReportPersistenceService(postRepository, locationRepository);
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void shouldSaveLocationBeforePostAndMapReportAndPhotoFields() {
        CreateLostReportCommand command = new CreateLostReportCommand(
                " Lost dog ", " Brown dog with a blue collar ", "DOG", LOST_AT,
                new BigDecimal("41.387400"), new BigDecimal("2.168600"), new BigDecimal("5.00"),
                2, AgeUnit.MONTHS
        );
        when(locationRepository.save(any(LocationEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(postRepository.save(any(PostEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        PersistenceAttempt attempt = new PersistenceAttempt();

        LostReportResult result = service.persist(
                USER_ID,
                command,
                POST_ID,
                LOCATION_ID,
                "Lost dog",
                "Brown dog with a blue collar",
                ANIMAL_TYPE_ID,
                "DOG",
                STATUS_ID,
                "ACTIVE",
                CREATED_AT,
                "https://res.cloudinary.com/demo/image/upload/photo.png",
                "rastro/lost-reports/" + POST_ID,
                attempt
        );

        ArgumentCaptor<LocationEntity> location = ArgumentCaptor.forClass(LocationEntity.class);
        ArgumentCaptor<PostEntity> post = ArgumentCaptor.forClass(PostEntity.class);
        InOrder saveOrder = inOrder(locationRepository, postRepository);
        saveOrder.verify(locationRepository).save(location.capture());
        saveOrder.verify(postRepository).save(post.capture());

        assertEquals(LOCATION_ID, location.getValue().getId());
        assertEquals(command.latitude(), location.getValue().getLatitude());
        assertEquals(command.longitude(), location.getValue().getLongitude());
        assertEquals(POST_ID, post.getValue().getId());
        assertEquals(USER_ID, post.getValue().getUserId());
        assertEquals("Lost dog", post.getValue().getTitle());
        assertEquals("Brown dog with a blue collar", post.getValue().getDescription());
        assertEquals(ANIMAL_TYPE_ID, post.getValue().getAnimalTypeId());
        assertEquals(STATUS_ID, post.getValue().getPublicationStatusId());
        assertEquals(PostType.LOST, post.getValue().getPostType());
        assertEquals(2, post.getValue().getApproxAge());
        assertEquals(AgeUnit.MONTHS, post.getValue().getAgeUnit());
        assertEquals("https://res.cloudinary.com/demo/image/upload/photo.png", post.getValue().getPhoto());
        assertEquals("rastro/lost-reports/" + POST_ID, post.getValue().getPhotoPublicId());
        assertEquals(CREATED_AT, post.getValue().getCreatedDate());
        assertEquals(CREATED_AT, post.getValue().getLastUpdate());
        assertEquals(LOST_AT, post.getValue().getLostAt());
        assertEquals(command.searchRadiusKm(), post.getValue().getSearchRadius());
        assertEquals(LOCATION_ID, post.getValue().getLocationId());
        assertEquals(POST_ID, result.id());
        assertEquals("ACTIVE", result.status());
        assertEquals("https://res.cloudinary.com/demo/image/upload/photo.png", result.photoUrl());
        assertEquals(PersistenceAttempt.Status.ACTIVE, attempt.status());
        assertNotNull(attempt.result());
    }
}
