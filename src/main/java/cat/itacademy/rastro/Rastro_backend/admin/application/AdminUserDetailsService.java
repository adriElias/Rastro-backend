package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.application.UserProfilePort;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

public class AdminUserDetailsService {

    private final UserProfilePort userProfilePort;
    private final AdminAuditPort auditPort;

    public AdminUserDetailsService(UserProfilePort userProfilePort, AdminAuditPort auditPort) {
        this.userProfilePort = userProfilePort;
        this.auditPort = auditPort;
    }

    public AdminUserDetails get(UUID userId) {
        return AdminUserDetails.from(findUser(userId));
    }

    @Transactional
    public AdminUserDetails update(UUID administratorId, UUID userId, AdminProfileUpdate update) {
        if (!update.nameProvided() && !update.lastNameProvided() && !update.phoneNumberProvided()) {
            throw new IllegalArgumentException("At least one editable property is required");
        }
        User current = findUser(userId);
        User updated = new User(
                current.id(),
                update.nameProvided() ? update.name() : current.name(),
                update.lastNameProvided() ? update.lastName() : current.lastName(),
                current.email(),
                current.passwordHash(),
                update.phoneNumberProvided() ? update.phoneNumber() : current.phoneNumber(),
                current.registrationDate(),
                current.role(),
                current.accountStatus()
        );
        userProfilePort.update(updated);
        auditPort.record(new AdminAuditEntry(administratorId, userId,
                AdminAuditOperation.PROFILE_UPDATED, null, null, "SUCCESS"));
        return AdminUserDetails.from(updated);
    }

    private User findUser(UUID userId) {
        return userProfilePort.findById(new UserId(userId)).orElseThrow(AdminUserNotFoundException::new);
    }
}
