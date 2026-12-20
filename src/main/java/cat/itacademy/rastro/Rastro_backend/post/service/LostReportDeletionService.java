package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class LostReportDeletionService {
    private final ReportDeletionCoordinator coordinator;

    public LostReportDeletionService(ReportDeletionCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    public void delete(UUID reportId, UUID ownerId) {
        try {
            coordinator.delete(reportId, ownerId, PostType.LOST);
        } catch (ReportDeletionNotFoundException exception) {
            throw new LostReportNotFoundException();
        } catch (ReportDeletionConflictException exception) {
            throw new LostReportDeletionConflictException();
        } catch (ReportDeletionUncertainException exception) {
            throw new LostReportDeletionUncertainException(exception.getCause());
        }
    }
}
