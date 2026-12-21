package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminAccountStatusServiceTest {

    private final AdminAccountStatusPort port = mock(AdminAccountStatusPort.class);
    private final AdminAuditPort auditPort = mock(AdminAuditPort.class);
    private final AdminAccountStatusService service = new AdminAccountStatusService(port, auditPort);
    private final UUID administratorId = UUID.randomUUID();
    private final UUID targetId = UUID.randomUUID();

    @Test
    void shouldBlockUserWhenAtLeastOneActiveAdministratorRemains() {
        when(port.lockAdministratorsInIdOrder()).thenReturn(List.of(
                new AdminLockedAccount(administratorId, AccountStatus.ACTIVE)
        ));
        when(port.findTarget(targetId)).thenReturn(Optional.of(
                new AdminAccountStatusTarget(UserRole.USER, AccountStatus.ACTIVE)
        ));

        AdminAccountStatusResult result = service.block(administratorId, targetId);

        assertEquals(AccountStatus.BLOCKED, result.accountStatus());
        assertEquals(true, result.changed());
        verify(port).updateStatus(targetId, AccountStatus.BLOCKED);
        verify(auditPort).record(org.mockito.ArgumentMatchers.argThat(event ->
                event.administratorId().equals(administratorId)
                        && event.targetUserId().equals(targetId)
                        && event.operation() == AdminAuditOperation.BLOCK
                        && event.previousStatus() == AccountStatus.ACTIVE
                        && event.newStatus() == AccountStatus.BLOCKED));
    }

    @Test
    void shouldRejectSelfBlocking() {
        assertThrows(AdminUserConflictException.class, () -> service.block(administratorId, administratorId));
        verify(port, never()).lockAdministratorsInIdOrder();
    }

    @Test
    void shouldProtectLastActiveAdministrator() {
        when(port.lockAdministratorsInIdOrder()).thenReturn(List.of(
                new AdminLockedAccount(administratorId, AccountStatus.ACTIVE)
        ));
        when(port.findTarget(administratorId)).thenReturn(Optional.of(
                new AdminAccountStatusTarget(UserRole.ADMIN, AccountStatus.ACTIVE)
        ));

        AdminUserConflictException conflict = assertThrows(AdminUserConflictException.class,
                () -> service.block(UUID.randomUUID(), administratorId));

        assertEquals("LAST_ACTIVE_ADMIN", conflict.code());
        verify(port, never()).updateStatus(administratorId, AccountStatus.BLOCKED);
    }

    @Test
    void shouldMakeRepeatedBlockIdempotentWithoutAnotherTransition() {
        when(port.lockAdministratorsInIdOrder()).thenReturn(List.of(
                new AdminLockedAccount(administratorId, AccountStatus.ACTIVE)
        ));
        when(port.findTarget(targetId)).thenReturn(Optional.of(
                new AdminAccountStatusTarget(UserRole.USER, AccountStatus.BLOCKED)
        ));

        AdminAccountStatusResult result = service.block(administratorId, targetId);

        assertFalse(result.changed());
        verify(port, never()).updateStatus(targetId, AccountStatus.BLOCKED);
        verify(auditPort, never()).record(org.mockito.ArgumentMatchers.any());
    }
}
