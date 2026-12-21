package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.application.UserProfilePort;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;

import java.util.UUID;

public class AdminUserDetailsService {

    private final UserProfilePort userProfilePort;

    public AdminUserDetailsService(UserProfilePort userProfilePort) {
        this.userProfilePort = userProfilePort;
    }

    public AdminUserDetails get(UUID userId) {
        return AdminUserDetails.from(findUser(userId));
    }

    public AdminUserDetails update(UUID userId, AdminProfileUpdate update) {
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
        return AdminUserDetails.from(updated);
    }

    private User findUser(UUID userId) {
        return userProfilePort.findById(new UserId(userId)).orElseThrow(AdminUserNotFoundException::new);
    }
}
