package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.controller;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserListingService;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserPageResponse;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "Admin users")
public class AdminUserController {

    private final AdminUserListingService listingService;

    public AdminUserController(AdminUserListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping
    @Operation(summary = "List and filter users")
    public ResponseEntity<AdminUserPageResponse> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(listingService.list(search, role, accountStatus, page, size));
    }
}
