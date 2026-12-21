package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;

public class AdminUserListingService {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 50;

    private final AdminUserListingPort listingPort;

    public AdminUserListingService(AdminUserListingPort listingPort) {
        this.listingPort = listingPort;
    }

    public AdminUserPageResponse list(
            String search, UserRole role, AccountStatus accountStatus, Integer page, Integer size
    ) {
        int requestedPage = page == null ? DEFAULT_PAGE : page;
        int requestedSize = size == null ? DEFAULT_SIZE : size;
        if (requestedPage < 0 || requestedSize < 1) {
            throw new IllegalArgumentException("Page must be non-negative and size must be positive");
        }
        int effectiveSize = Math.min(requestedSize, MAX_SIZE);
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        AdminUserPage result = listingPort.findUsers(normalizedSearch, role, accountStatus,
                requestedPage, effectiveSize);
        int totalPages = (int) Math.ceil((double) result.totalElements() / effectiveSize);
        return new AdminUserPageResponse(result.content(), requestedPage, effectiveSize,
                result.totalElements(), totalPages, requestedPage == 0,
                totalPages == 0 || requestedPage >= totalPages - 1);
    }
}
