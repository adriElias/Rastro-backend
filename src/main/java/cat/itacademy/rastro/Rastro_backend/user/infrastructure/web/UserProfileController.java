package cat.itacademy.rastro.Rastro_backend.user.infrastructure.web;

import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.FieldErrorResponse;
import cat.itacademy.rastro.Rastro_backend.user.application.GetUserProfileUseCase;
import cat.itacademy.rastro.Rastro_backend.user.application.InvalidUserProfileException;
import cat.itacademy.rastro.Rastro_backend.user.application.UpdateUserProfileCommand;
import cat.itacademy.rastro.Rastro_backend.user.application.UpdateUserProfileUseCase;
import cat.itacademy.rastro.Rastro_backend.user.application.UserProfileNotFoundException;
import cat.itacademy.rastro.Rastro_backend.user.application.UserProfileResult;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;
import tools.jackson.databind.JsonNode;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users/me")
public class UserProfileController {

    private static final Set<String> ALLOWED_FIELDS = Set.of("name", "lastName", "phoneNumber");

    private final GetUserProfileUseCase getUserProfileUseCase;
    private final UpdateUserProfileUseCase updateUserProfileUseCase;

    public UserProfileController(
            GetUserProfileUseCase getUserProfileUseCase,
            UpdateUserProfileUseCase updateUserProfileUseCase
    ) {
        this.getUserProfileUseCase = getUserProfileUseCase;
        this.updateUserProfileUseCase = updateUserProfileUseCase;
    }

    @GetMapping
    @Operation(summary = "Get the authenticated user's profile", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Current user's public profile"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Authenticated user not found")
    })
    public ResponseEntity<UserProfileResult> get(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(getUserProfileUseCase.get(new UserId(UUID.fromString(jwt.getSubject()))));
    }

    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update editable fields of the authenticated user's profile", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Updated current user's profile"),
            @ApiResponse(responseCode = "400", description = "Invalid or unsupported profile fields"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Authenticated user not found")
    })
    public ResponseEntity<UserProfileResult> update(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody JsonNode request
    ) {
        ParsedProfileUpdate parsed = parseRequest(request);
        UserProfileResult result = updateUserProfileUseCase.update(
                new UserId(UUID.fromString(jwt.getSubject())),
                parsed.command()
        );
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }

    @ExceptionHandler(InvalidUserProfileException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidProfile(InvalidUserProfileException exception) {
        List<FieldErrorResponse> fieldErrors = exception.fieldErrors().stream()
                .map(error -> new FieldErrorResponse(error.field(), error.message()))
                .toList();
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "INVALID_REQUEST",
                "The profile request is invalid",
                fieldErrors
        ));
    }

    @ExceptionHandler(HttpMessageConversionException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableRequest(HttpMessageConversionException exception) {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "INVALID_REQUEST",
                "The profile request is invalid",
                List.of(new FieldErrorResponse("request", "Request body must be valid JSON"))
        ));
    }

    @ExceptionHandler(UserProfileNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingUser(UserProfileNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiErrorResponse(
                "USER_NOT_FOUND",
                "The authenticated user was not found",
                List.of()
        ));
    }

    private ParsedProfileUpdate parseRequest(JsonNode request) {
        if (request == null || !request.isObject()) {
            throw invalid("request", "Request body must be a JSON object");
        }

        for (Map.Entry<String, JsonNode> property : request.properties()) {
            String field = property.getKey();
            if (!ALLOWED_FIELDS.contains(field)) {
                throw invalid(field, "This field cannot be changed");
            }
        }

        JsonNode name = request.get("name");
        JsonNode lastName = request.get("lastName");
        JsonNode phoneNumber = request.get("phoneNumber");
        List<InvalidUserProfileException.ProfileFieldError> errors = new ArrayList<>();
        if (name == null || !name.isTextual()) {
            errors.add(new InvalidUserProfileException.ProfileFieldError("name", "Name is required"));
        }
        if (lastName == null || !lastName.isTextual()) {
            errors.add(new InvalidUserProfileException.ProfileFieldError("lastName", "Last name is required"));
        }
        if (phoneNumber != null && !phoneNumber.isNull() && !phoneNumber.isTextual()) {
            errors.add(new InvalidUserProfileException.ProfileFieldError("phoneNumber", "Phone number must be text or null"));
        }
        if (!errors.isEmpty()) throw new InvalidUserProfileException(errors);

        boolean phoneProvided = phoneNumber != null;
        String phoneValue = phoneProvided && phoneNumber.isTextual() ? phoneNumber.textValue() : null;
        return new ParsedProfileUpdate(new UpdateUserProfileCommand(
                name.textValue(),
                lastName.textValue(),
                phoneValue,
                phoneProvided
        ));
    }

    private InvalidUserProfileException invalid(String field, String message) {
        return new InvalidUserProfileException(List.of(
                new InvalidUserProfileException.ProfileFieldError(field, message)
        ));
    }

    private record ParsedProfileUpdate(UpdateUserProfileCommand command) {
    }
}
