package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.post.service.ReportPaginationException;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.FieldErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice(assignableTypes = MyReportsController.class)
public class MyReportsExceptionHandler {
    @ExceptionHandler(ReportPaginationException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidRequest(ReportPaginationException exception) {
        List<FieldErrorResponse> fieldErrors = exception.fieldErrors().entrySet().stream()
                .map(entry -> new FieldErrorResponse(entry.getKey(), entry.getValue()))
                .toList();
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "INVALID_REQUEST", "The report request is invalid", fieldErrors));
    }
}
