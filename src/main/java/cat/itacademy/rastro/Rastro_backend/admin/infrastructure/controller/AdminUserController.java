package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.controller;

import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserListingService;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserPageResponse;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserDetails;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserDetailsService;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminProfileUpdate;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import tools.jackson.databind.JsonNode;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "Admin users")
public class AdminUserController {

    private static final Set<String> EDITABLE_FIELDS = Set.of("name", "lastName", "phoneNumber");

    private final AdminUserListingService listingService;
    private final AdminUserDetailsService detailsService;

    public AdminUserController(AdminUserListingService listingService, AdminUserDetailsService detailsService) {
        this.listingService = listingService;
        this.detailsService = detailsService;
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

    @GetMapping("/{id}")
    @Operation(summary = "Get user details")
    public ResponseEntity<AdminUserDetails> getUser(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(detailsService.get(id));
    }

    @PatchMapping(value = "/{id}", consumes = "application/json")
    @Operation(summary = "Update permitted user profile fields")
    public ResponseEntity<AdminUserDetails> updateUser(@PathVariable UUID id, @RequestBody JsonNode request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(detailsService.update(id, parseUpdate(request)));
    }

    private AdminProfileUpdate parseUpdate(JsonNode request) {
        if (request == null || !request.isObject()) {
            throw new IllegalArgumentException("Request body must be an object");
        }
        for (Map.Entry<String, JsonNode> property : request.properties()) {
            if (!EDITABLE_FIELDS.contains(property.getKey())) {
                throw new IllegalArgumentException("Property cannot be changed: " + property.getKey());
            }
        }
        JsonNode name = request.get("name");
        JsonNode lastName = request.get("lastName");
        JsonNode phoneNumber = request.get("phoneNumber");
        if (name != null && !name.isTextual()) {
            throw new IllegalArgumentException("Name must be text");
        }
        if (lastName != null && !lastName.isTextual()) {
            throw new IllegalArgumentException("Last name must be text");
        }
        if (phoneNumber != null && !phoneNumber.isNull() && !phoneNumber.isTextual()) {
            throw new IllegalArgumentException("Phone number must be text or null");
        }
        return new AdminProfileUpdate(
                name == null ? null : name.textValue(), name != null,
                lastName == null ? null : lastName.textValue(), lastName != null,
                phoneNumber == null || phoneNumber.isNull() ? null : phoneNumber.textValue(), phoneNumber != null
        );
    }
}
