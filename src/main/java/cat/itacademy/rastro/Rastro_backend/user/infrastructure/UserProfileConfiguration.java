package cat.itacademy.rastro.Rastro_backend.user.infrastructure;

import cat.itacademy.rastro.Rastro_backend.user.application.GetUserProfileUseCase;
import cat.itacademy.rastro.Rastro_backend.user.application.UpdateUserProfileUseCase;
import cat.itacademy.rastro.Rastro_backend.user.application.UserProfilePort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class UserProfileConfiguration {

    @Bean
    GetUserProfileUseCase getUserProfileUseCase(UserProfilePort userProfilePort) {
        return new GetUserProfileUseCase(userProfilePort);
    }

    @Bean
    UpdateUserProfileUseCase updateUserProfileUseCase(
            UserProfilePort userProfilePort
    ) {
        return new UpdateUserProfileUseCase(userProfilePort);
    }
}
