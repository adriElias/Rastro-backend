package cat.itacademy.rastro.Rastro_backend.admin.infrastructure;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserListingPort;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserListingService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AdminConfiguration {

    @Bean
    AdminUserListingService adminUserListingService(AdminUserListingPort listingPort) {
        return new AdminUserListingService(listingPort);
    }
}
