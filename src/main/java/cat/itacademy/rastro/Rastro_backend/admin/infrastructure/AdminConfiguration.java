package cat.itacademy.rastro.Rastro_backend.admin.infrastructure;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserListingPort;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserListingService;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserDetailsService;
import cat.itacademy.rastro.Rastro_backend.user.application.UserProfilePort;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAccountStatusPort;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAccountStatusService;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminAuditPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AdminConfiguration {

    @Bean
    AdminUserListingService adminUserListingService(AdminUserListingPort listingPort) {
        return new AdminUserListingService(listingPort);
    }

    @Bean
    AdminUserDetailsService adminUserDetailsService(UserProfilePort userProfilePort, AdminAuditPort auditPort) {
        return new AdminUserDetailsService(userProfilePort, auditPort);
    }

    @Bean
    AdminAccountStatusService adminAccountStatusService(AdminAccountStatusPort accountStatusPort,
                                                        AdminAuditPort auditPort) {
        return new AdminAccountStatusService(accountStatusPort, auditPort);
    }
}
