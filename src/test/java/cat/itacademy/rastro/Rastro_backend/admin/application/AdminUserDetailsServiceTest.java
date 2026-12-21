package cat.itacademy.rastro.Rastro_backend.admin.application;

import cat.itacademy.rastro.Rastro_backend.user.application.UserProfilePort;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.Email;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.PasswordHash;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserDetailsServiceTest {

    private final UserProfilePort userProfilePort = mock(UserProfilePort.class);
    private final AdminAuditPort auditPort = mock(AdminAuditPort.class);
    private final AdminUserDetailsService service = new AdminUserDetailsService(userProfilePort, auditPort);
    private final User original = new User(
            new UserId(UUID.randomUUID()), "Adriana", "Elias", new Email("adriana@example.com"),
            new PasswordHash("stored-hash"), "555123456", Instant.parse("2026-01-01T10:00:00Z"),
            UserRole.ADMIN, AccountStatus.ACTIVE
    );

    @Test
    void shouldReturnExplicitDetailsWithoutPasswordHash() {
        when(userProfilePort.findById(original.id())).thenReturn(Optional.of(original));

        AdminUserDetails result = service.get(original.id().value());

        assertEquals(original.email().value(), result.email());
        assertEquals(original.phoneNumber(), result.phoneNumber());
        assertEquals(original.role(), result.role());
        assertEquals(original.accountStatus(), result.accountStatus());
        org.junit.jupiter.api.Assertions.assertFalse(result.toString().contains("stored-hash"));
    }

    @Test
    void shouldUpdateOnlyProvidedPersonalFieldsAndPreserveProtectedAccountData() {
        when(userProfilePort.findById(original.id())).thenReturn(Optional.of(original));

        UUID administratorId = UUID.randomUUID();
        service.update(administratorId, original.id().value(),
                new AdminProfileUpdate("Ariadna", true, null, false, null, false));

        var saved = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userProfilePort).update(saved.capture());
        assertEquals("Ariadna", saved.getValue().name());
        assertEquals(original.lastName(), saved.getValue().lastName());
        assertEquals(original.email(), saved.getValue().email());
        assertEquals(original.passwordHash(), saved.getValue().passwordHash());
        assertEquals(original.role(), saved.getValue().role());
        assertEquals(original.accountStatus(), saved.getValue().accountStatus());
        verify(auditPort).record(org.mockito.ArgumentMatchers.argThat(event ->
                event.administratorId().equals(administratorId)
                        && event.targetUserId().equals(original.id().value())
                        && event.operation() == AdminAuditOperation.PROFILE_UPDATED));
    }

    @Test
    void shouldRejectMissingUser() {
        when(userProfilePort.findById(any(UserId.class))).thenReturn(Optional.empty());

        assertThrows(AdminUserNotFoundException.class, () -> service.get(UUID.randomUUID()));
    }
}
