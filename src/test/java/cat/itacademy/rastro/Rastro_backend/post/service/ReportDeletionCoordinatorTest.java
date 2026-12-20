package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.repository.PostRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportDeletionCoordinatorTest {
    private static final UUID REPORT_ID = UUID.randomUUID();
    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final String PHOTO_ID = "rastro/found-reports/" + REPORT_ID;
    @Mock private ReportDeletionPersistenceService persistence;
    @Mock private PostRepository posts;
    @Mock private ReportImageCleanupService cleanup;

    @Test
    void cleansThePhotoOnlyAfterConfirmedCommit() {
        doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(3);
            attempt.photoPublicId(PHOTO_ID);
            attempt.status(DeletePersistenceAttempt.Status.COMMITTED);
            return null;
        }).when(persistence).delete(eq(REPORT_ID), eq(OWNER_ID), eq(PostType.FOUND), any());

        coordinator().delete(REPORT_ID, OWNER_ID, PostType.FOUND);

        verify(cleanup).cleanupIfUnreferenced(REPORT_ID, PostType.FOUND, PHOTO_ID);
    }

    @Test
    void preservesPhotoAfterConfirmedRollback() {
        doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(3);
            attempt.photoPublicId(PHOTO_ID);
            attempt.status(DeletePersistenceAttempt.Status.ROLLED_BACK);
            throw new IllegalStateException("rollback");
        }).when(persistence).delete(eq(REPORT_ID), eq(OWNER_ID), eq(PostType.FOUND), any());
        assertThrows(IllegalStateException.class, () -> coordinator().delete(REPORT_ID, OWNER_ID, PostType.FOUND));
        verify(cleanup, never()).cleanupIfUnreferenced(any(), any(), any());
    }

    @Test
    void returnsUncertainWhenVerificationFailsAndPreservesPhoto() {
        doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(3);
            attempt.photoPublicId(PHOTO_ID);
            attempt.status(DeletePersistenceAttempt.Status.UNKNOWN);
            throw new IllegalStateException("commit unknown");
        }).when(persistence).delete(eq(REPORT_ID), eq(OWNER_ID), eq(PostType.FOUND), any());
        when(posts.existsById(REPORT_ID)).thenThrow(new IllegalStateException("verification unavailable"));
        assertThrows(ReportDeletionUncertainException.class,
                () -> coordinator().delete(REPORT_ID, OWNER_ID, PostType.FOUND));
        verify(cleanup, never()).cleanupIfUnreferenced(any(), any(), any());
    }

    @Test
    void mapsOnlyModerationForeignKeyViolationToConflict() {
        doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(3);
            attempt.status(DeletePersistenceAttempt.Status.ROLLED_BACK);
            throw new ConstraintViolationException("moderated", null, "fk_moderation_post");
        }).when(persistence).delete(eq(REPORT_ID), eq(OWNER_ID), eq(PostType.FOUND), any());
        assertThrows(ReportDeletionConflictException.class,
                () -> coordinator().delete(REPORT_ID, OWNER_ID, PostType.FOUND));
    }

    @Test
    void doesNotMapUnrelatedForeignKeyViolationToModerationConflict() {
        doAnswer(invocation -> {
            DeletePersistenceAttempt attempt = invocation.getArgument(3);
            attempt.status(DeletePersistenceAttempt.Status.ROLLED_BACK);
            throw new ConstraintViolationException("unrelated", null, "fk_post_user");
        }).when(persistence).delete(eq(REPORT_ID), eq(OWNER_ID), eq(PostType.FOUND), any());
        assertThrows(ConstraintViolationException.class,
                () -> coordinator().delete(REPORT_ID, OWNER_ID, PostType.FOUND));
    }

    private ReportDeletionCoordinator coordinator() {
        return new ReportDeletionCoordinator(persistence, posts, cleanup);
    }
}
