package cat.itacademy.rastro.Rastro_backend.user.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;

public class GetUserProfileUseCase {

    private final UserProfilePort userProfilePort;

    public GetUserProfileUseCase(UserProfilePort userProfilePort) {
        this.userProfilePort = userProfilePort;
    }

    public UserProfileResult get(UserId userId) {
        return userProfilePort.findById(userId)
                .map(UserProfileResult::from)
                .orElseThrow(UserProfileNotFoundException::new);
    }
}
