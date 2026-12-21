package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

public class AdminAccountStatusService {

    private final AdminAccountStatusPort accountStatusPort;
    private final AdminAuditPort auditPort;

    public AdminAccountStatusService(AdminAccountStatusPort accountStatusPort, AdminAuditPort auditPort) {
        this.accountStatusPort = accountStatusPort;
        this.auditPort = auditPort;
    }

    @Transactional
    public AdminAccountStatusResult block(UUID administratorId, UUID targetUserId) {
        if (administratorId.equals(targetUserId)) {
            throw new AdminUserConflictException("SELF_BLOCKING");
        }
        return changeStatus(administratorId, targetUserId, AccountStatus.BLOCKED);
    }

    @Transactional
    public AdminAccountStatusResult reactivate(UUID administratorId, UUID targetUserId) {
        return changeStatus(administratorId, targetUserId, AccountStatus.ACTIVE);
    }

    private AdminAccountStatusResult changeStatus(UUID administratorId, UUID targetUserId, AccountStatus newStatus) {
        var administrators = accountStatusPort.lockAdministratorsInIdOrder();
        AdminAccountStatusTarget target = accountStatusPort.findTarget(targetUserId)
                .orElseThrow(AdminUserNotFoundException::new);
        if (target.accountStatus() == newStatus) {
            return new AdminAccountStatusResult(targetUserId, target.accountStatus(), newStatus, false);
        }
        if (newStatus == AccountStatus.BLOCKED && target.role() == UserRole.ADMIN
                && administrators.stream().filter(account -> account.accountStatus() == AccountStatus.ACTIVE).count() <= 1) {
            throw new AdminUserConflictException("LAST_ACTIVE_ADMIN");
        }
        accountStatusPort.updateStatus(targetUserId, newStatus);
        AdminAuditOperation operation = newStatus == AccountStatus.BLOCKED
                ? AdminAuditOperation.BLOCK : AdminAuditOperation.REACTIVATE;
        auditPort.record(new AdminAuditEntry(administratorId, targetUserId, operation,
                target.accountStatus(), newStatus, "SUCCESS"));
        return new AdminAccountStatusResult(targetUserId, target.accountStatus(), newStatus, true);
    }
}
