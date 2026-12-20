package cat.itacademy.rastro.Rastro_backend.user.application;

import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;

import java.util.Optional;

public interface UserProfilePort {

    Optional<User> findById(UserId userId);

    void update(User user);
}
