package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;

public interface AdminUserListingPort {

    AdminUserPage findUsers(String search, UserRole role, AccountStatus accountStatus, int page, int size);
}
