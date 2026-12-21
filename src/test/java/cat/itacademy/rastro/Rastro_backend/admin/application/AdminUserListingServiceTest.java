package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserListingServiceTest {

    private final AdminUserListingPort port = mock(AdminUserListingPort.class);
    private final AdminUserListingService service = new AdminUserListingService(port);

    @Test
    void shouldApplyDefaultPaginationAndReturnDeterministicPageMetadata() {
        AdminUserSummary user = new AdminUserSummary(
                UUID.randomUUID(), "Adriana", "Elias", "adriana@example.com", UserRole.USER,
                AccountStatus.ACTIVE, Instant.parse("2026-01-01T10:00:00Z")
        );
        when(port.findUsers(null, null, null, 0, 20)).thenReturn(new AdminUserPage(List.of(user), 1));

        AdminUserPageResponse result = service.list(null, null, null, null, null);

        assertEquals(0, result.page());
        assertEquals(20, result.size());
        assertEquals(1, result.totalElements());
        assertEquals(1, result.totalPages());
        assertEquals(user.id(), result.content().getFirst().id());
        verify(port).findUsers(null, null, null, 0, 20);
    }

    @Test
    void shouldCapRequestedPageSizeAtFifty() {
        when(port.findUsers("ana", UserRole.ADMIN, AccountStatus.BLOCKED, 2, 50))
                .thenReturn(new AdminUserPage(List.of(), 0));

        AdminUserPageResponse result = service.list("ana", UserRole.ADMIN, AccountStatus.BLOCKED, 2, 500);

        assertEquals(50, result.size());
        assertEquals(0, result.totalPages());
        verify(port).findUsers("ana", UserRole.ADMIN, AccountStatus.BLOCKED, 2, 50);
    }

    @Test
    void shouldRejectNegativePageAndNonPositiveSize() {
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> service.list(null, null, null, -1, 20));
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> service.list(null, null, null, 0, 0));
    }
}
