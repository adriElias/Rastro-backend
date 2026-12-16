package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.service.ImageUploadService;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LostReportDeletionServiceTest {
    private static final UUID REPORT_ID = UUID.fromString("5d0ca7a1-8101-4f4b-82a4-60edfc99ec43");
    private static final UUID OWNER_ID = UUID.fromString("8b24cc18-f243-4dc6-a809-c755c28d61a4");
    private static final String MANAGED_ID = "rastro/lost-reports/" + REPORT_ID;

    @Mock private LostReportDeletionPersistenceService persistence;
    @Mock private PostRepository postRepository;
    @Mock private ImageUploadService imageUploadService;
    private LostReportDeletionService service;

    @BeforeEach
    void setUp() {
        service = new LostReportDeletionService(persistence, postRepository, imageUploadService);
    }

    @Test
    void deletesManagedPhotographOnlyAfterConfirmedDatabaseCommit() {
        when(postRepository.existsByPhotoPublicId(MANAGED_ID)).thenReturn(false);
        org.mockito.Mockito.doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(2);
            attempt.photoPublicId(MANAGED_ID);
            attempt.status(DeletePersistenceAttempt.Status.COMMITTED);
            return null;
        }).when(persistence).delete(any(), any(), any());

        service.delete(REPORT_ID, OWNER_ID);

        verify(imageUploadService).deleteObsolete(new ImagePublicId(MANAGED_ID));
    }

    @Test
    void neverDeletesPhotographAfterConfirmedRollbackOrUncertainOutcome() {
        org.mockito.Mockito.doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(2);
            attempt.photoPublicId(MANAGED_ID);
            attempt.status(DeletePersistenceAttempt.Status.ROLLED_BACK);
            throw new IllegalStateException("rollback");
        }).when(persistence).delete(any(), any(), any());
        assertThrows(IllegalStateException.class, () -> service.delete(REPORT_ID, OWNER_ID));
        verify(imageUploadService, never()).deleteObsolete(any());
    }

    @Test
    void doesNotSendLegacyExternalPhotographToCloudinary() {
        org.mockito.Mockito.doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(2);
            attempt.photoPublicId("legacy-photo");
            attempt.status(DeletePersistenceAttempt.Status.COMMITTED);
            return null;
        }).when(persistence).delete(any(), any(), any());

        service.delete(REPORT_ID, OWNER_ID);

        verify(imageUploadService, never()).deleteObsolete(any());
    }

    @Test
    void keepsManagedPhotographWhenAnotherReportStillReferencesIt() {
        when(postRepository.existsByPhotoPublicId(MANAGED_ID)).thenReturn(true);
        org.mockito.Mockito.doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(2);
            attempt.photoPublicId(MANAGED_ID);
            attempt.status(DeletePersistenceAttempt.Status.COMMITTED);
            return null;
        }).when(persistence).delete(any(), any(), any());

        service.delete(REPORT_ID, OWNER_ID);

        verify(imageUploadService, never()).deleteObsolete(any());
    }

    @Test
    void reportsUncertainOutcomeWithoutCleaningPhotographWhenDatabaseStillShowsReport() {
        org.mockito.Mockito.doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(2);
            attempt.photoPublicId(MANAGED_ID);
            attempt.status(DeletePersistenceAttempt.Status.UNKNOWN);
            throw new IllegalStateException("commit result unavailable");
        }).when(persistence).delete(any(), any(), any());
        when(postRepository.existsById(REPORT_ID)).thenReturn(true);

        LostReportDeletionUncertainException exception = assertThrows(LostReportDeletionUncertainException.class,
                () -> service.delete(REPORT_ID, OWNER_ID));

        assertTrue(exception.getMessage().contains("commit result unavailable"));
        verify(imageUploadService, never()).deleteObsolete(any());
    }

    @Test
    void doesNotTranslateAnUnrelatedForeignKeyViolationIntoModerationConflict() {
        org.mockito.Mockito.doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(2);
            attempt.status(DeletePersistenceAttempt.Status.ROLLED_BACK);
            throw new org.hibernate.exception.ConstraintViolationException("reference violation", null, "fk_post_user");
        }).when(persistence).delete(any(), any(), any());

        assertThrows(org.hibernate.exception.ConstraintViolationException.class,
                () -> service.delete(REPORT_ID, OWNER_ID));
    }
}
