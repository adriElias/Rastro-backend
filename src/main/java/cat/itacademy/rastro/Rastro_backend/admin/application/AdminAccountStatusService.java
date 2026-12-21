package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

public class AdminAccountStatusService {

    private final AdminAccountStatusPort accountStatusPort;

    public AdminAccountStatusService(AdminAccountStatusPort accountStatusPort) {
        this.accountStatusPort = accountStatusPort;
    }

    @Transactional
    public AdminAccountStatusResult block(UUID administratorId, UUID targetUserId) {
        if (administratorId.equals(targetUserId)) {
            throw new AdminUserConflictException("SELF_BLOCKING");
        }
        return changeStatus(targetUserId, AccountStatus.BLOCKED);
    }

    @Transactional
    public AdminAccountStatusResult reactivate(UUID administratorId, UUID targetUserId) {
        return changeStatus(targetUserId, AccountStatus.ACTIVE);
    }

    private AdminAccountStatusResult changeStatus(UUID targetUserId, AccountStatus newStatus) {
        var administrators = accountStatusPort.lockAdministratorsInIdOrder();
        AdminAccountStatusTarget target = accountStatusPort.findTarget(targetUserId)
                .orElseThrow(AdminUserNotFoundException::new);
        if (target.accountStatus() == newStatus) {
            return new AdminAccountStatusResult(targetUserId, newStatus, false);
        }
        if (newStatus == AccountStatus.BLOCKED && target.role() == UserRole.ADMIN
                && administrators.stream().filter(account -> account.accountStatus() == AccountStatus.ACTIVE).count() <= 1) {
            throw new AdminUserConflictException("LAST_ACTIVE_ADMIN");
        }
        accountStatusPort.updateStatus(targetUserId, newStatus);
        return new AdminAccountStatusResult(targetUserId, newStatus, true);
    }
}
