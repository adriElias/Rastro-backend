package cat.itacademy.rastro.Rastro_backend.admin.infrastructure.controller;

import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserNotFoundException;
import cat.itacademy.rastro.Rastro_backend.admin.application.AdminUserConflictException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice(assignableTypes = AdminUserController.class)
public class AdminUserExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiErrorResponse> invalidRequest(IllegalArgumentException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiErrorResponse(
                "INVALID_REQUEST", "Invalid request", List.of()
        ));
    }

    @ExceptionHandler(AdminUserNotFoundException.class)
    ResponseEntity<ApiErrorResponse> userNotFound(AdminUserNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiErrorResponse(
                "USER_NOT_FOUND", "User not found", List.of()
        ));
    }

    @ExceptionHandler(AdminUserConflictException.class)
    ResponseEntity<ApiErrorResponse> conflict(AdminUserConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiErrorResponse(
                exception.code(), "The requested account operation conflicts with account rules", List.of()
        ));
    }
}
