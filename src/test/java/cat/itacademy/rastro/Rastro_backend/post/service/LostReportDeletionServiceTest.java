package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class LostReportDeletionServiceTest {
    @Mock private ReportDeletionCoordinator coordinator;

    @Test
    void delegatesThroughTheExplicitLostEntryPoint() {
        UUID reportId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        new LostReportDeletionService(coordinator).delete(reportId, ownerId);
        verify(coordinator).delete(reportId, ownerId, PostType.LOST);
    }
}
