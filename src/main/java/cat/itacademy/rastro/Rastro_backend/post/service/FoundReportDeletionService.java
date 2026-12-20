package cat.itacademy.rastro.Rastro_backend.post.service;

import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class FoundReportDeletionService {
    private final ReportDeletionCoordinator coordinator;

    public FoundReportDeletionService(ReportDeletionCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    public void delete(UUID reportId, UUID ownerId) {
        try {
            coordinator.delete(reportId, ownerId, PostType.FOUND);
        } catch (ReportDeletionNotFoundException exception) {
            throw new FoundReportNotFoundException();
        } catch (ReportDeletionConflictException exception) {
            throw new FoundReportDeletionConflictException();
        } catch (ReportDeletionUncertainException exception) {
            throw new FoundReportDeletionUncertainException(exception.getCause());
        }
    }
}
