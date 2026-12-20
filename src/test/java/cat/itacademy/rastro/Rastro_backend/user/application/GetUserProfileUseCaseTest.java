package cat.itacademy.rastro.Rastro_backend.user.application;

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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GetUserProfileUseCaseTest {

    @Test
    void shouldReturnOnlyPublicProfileFieldsForTheRequestedUser() {
        UserProfilePort lookup = mock(UserProfilePort.class);
        User user = user();
        when(lookup.findById(user.id())).thenReturn(Optional.of(user));

        UserProfileResult result = new GetUserProfileUseCase(lookup).get(user.id());

        assertEquals(new UserProfileResult("Example", "Person", "example@example.com", "+34600111222"), result);
        verify(lookup).findById(user.id());
    }

    @Test
    void shouldFailWhenTheAuthenticatedUserDoesNotExist() {
        UserProfilePort lookup = mock(UserProfilePort.class);
        UserId userId = new UserId(UUID.randomUUID());
        when(lookup.findById(userId)).thenReturn(Optional.empty());

        assertThrows(UserProfileNotFoundException.class, () -> new GetUserProfileUseCase(lookup).get(userId));
    }

    static User user() {
        return new User(new UserId(UUID.randomUUID()), "Example", "Person", new Email("example@example.com"),
                new PasswordHash("stored-hash"), "+34600111222", Instant.parse("2026-01-01T00:00:00Z"),
                UserRole.USER, AccountStatus.ACTIVE);
    }
}
