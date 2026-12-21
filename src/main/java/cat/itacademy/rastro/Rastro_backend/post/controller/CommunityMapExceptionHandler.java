package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.post.service.InvalidCommunityMapRequestException;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.FieldErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice(assignableTypes = CommunityMapController.class)
public class CommunityMapExceptionHandler {
    @ExceptionHandler(InvalidCommunityMapRequestException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidRequest(InvalidCommunityMapRequestException exception) {
        List<FieldErrorResponse> errors = exception.fieldErrors().entrySet().stream()
                .map(entry -> new FieldErrorResponse(entry.getKey(), entry.getValue()))
                .toList();
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "INVALID_REQUEST", exception.getMessage(), errors));
    }
}
