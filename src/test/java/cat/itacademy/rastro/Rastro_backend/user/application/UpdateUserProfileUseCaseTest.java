package cat.itacademy.rastro.Rastro_backend.user.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UpdateUserProfileUseCaseTest {

    @Test
    void shouldUpdateEditableFieldsAndPreserveProtectedFieldsAndOmittedPhone() {
        UserProfilePort lookup = mock(UserProfilePort.class);
        User current = GetUserProfileUseCaseTest.user();
        when(lookup.findById(current.id())).thenReturn(Optional.of(current));
        UpdateUserProfileUseCase useCase = new UpdateUserProfileUseCase(lookup);

        UserProfileResult result = useCase.update(current.id(),
                new UpdateUserProfileCommand(" Updated ", "Member", null, false));

        assertEquals(new UserProfileResult("Updated", "Member", current.email().value(), current.phoneNumber()), result);
        verify(lookup).update(new User(current.id(), "Updated", "Member", current.email(), current.passwordHash(),
                current.phoneNumber(), current.registrationDate(), current.role(), current.accountStatus()));
    }

    @Test
    void shouldClearPhoneWhenNullOrBlankIsExplicitlyProvided() {
        UserProfilePort lookup = mock(UserProfilePort.class);
        User current = GetUserProfileUseCaseTest.user();
        when(lookup.findById(current.id())).thenReturn(Optional.of(current));
        UpdateUserProfileUseCase useCase = new UpdateUserProfileUseCase(lookup);

        UserProfileResult result = useCase.update(current.id(),
                new UpdateUserProfileCommand("Example", "Person", "   ", true));

        assertNull(result.phoneNumber());
        verify(lookup).update(new User(current.id(), "Example", "Person", current.email(), current.passwordHash(),
                null, current.registrationDate(), current.role(), current.accountStatus()));
    }

    @Test
    void shouldRejectInvalidNamesWithoutPersisting() {
        UserProfilePort lookup = mock(UserProfilePort.class);
        User current = GetUserProfileUseCaseTest.user();
        when(lookup.findById(current.id())).thenReturn(Optional.of(current));
        UpdateUserProfileUseCase useCase = new UpdateUserProfileUseCase(lookup);

        InvalidUserProfileException exception = assertThrows(InvalidUserProfileException.class,
                () -> useCase.update(current.id(), new UpdateUserProfileCommand("Al", "Person", null, false)));

        assertEquals("name", exception.fieldErrors().getFirst().field());
        verify(lookup, never()).update(org.mockito.ArgumentMatchers.any(User.class));
    }

    @Test
    void shouldRejectPhoneNumbersLongerThanTheDomainLimitWithoutPersisting() {
        UserProfilePort lookup = mock(UserProfilePort.class);
        User current = GetUserProfileUseCaseTest.user();
        when(lookup.findById(current.id())).thenReturn(Optional.of(current));
        UpdateUserProfileUseCase useCase = new UpdateUserProfileUseCase(lookup);

        InvalidUserProfileException exception = assertThrows(InvalidUserProfileException.class,
                () -> useCase.update(current.id(), new UpdateUserProfileCommand(
                        "Example", "Person", "1".repeat(21), true)));

        assertEquals("phoneNumber", exception.fieldErrors().getFirst().field());
        verify(lookup, never()).update(org.mockito.ArgumentMatchers.any(User.class));
    }
}
