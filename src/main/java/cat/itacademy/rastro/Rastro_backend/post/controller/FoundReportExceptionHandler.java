package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.image.exception.ImageStorageUnavailableException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageTooLargeException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;
import cat.itacademy.rastro.Rastro_backend.image.exception.UnsupportedImageMediaTypeException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportCreationUncertainException;
import cat.itacademy.rastro.Rastro_backend.post.service.InvalidFoundReportException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportNotFoundException;
import cat.itacademy.rastro.Rastro_backend.post.service.ReportPaginationException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportUpdateUncertainException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportDeletionConflictException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportDeletionUncertainException;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.FieldErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@RestControllerAdvice(assignableTypes = FoundReportController.class)
public class FoundReportExceptionHandler {
    @ExceptionHandler(InvalidFoundReportException.class)
    ResponseEntity<ApiErrorResponse> invalid(InvalidFoundReportException exception) {
        List<FieldErrorResponse> fields = exception.fieldErrors().entrySet().stream()
                .map(entry -> new FieldErrorResponse(entry.getKey(), entry.getValue())).toList();
        return ResponseEntity.badRequest().body(new ApiErrorResponse("INVALID_REQUEST", exception.getMessage(), fields));
    }

    @ExceptionHandler(FoundReportNotFoundException.class)
    ResponseEntity<ApiErrorResponse> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiErrorResponse("REPORT_NOT_FOUND", "The found report was not found", List.of()));
    }

    @ExceptionHandler(ReportPaginationException.class)
    ResponseEntity<ApiErrorResponse> invalidPagination(ReportPaginationException exception) {
        List<FieldErrorResponse> fields = exception.fieldErrors().entrySet().stream()
                .map(entry -> new FieldErrorResponse(entry.getKey(), entry.getValue())).toList();
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "INVALID_REQUEST", "The found report request is invalid", fields));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiErrorResponse> malformed() { return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The found report request is invalid"); }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiErrorResponse> invalidPathParameter() {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The found report request is invalid");
    }

    @ExceptionHandler(InvalidImageException.class)
    ResponseEntity<ApiErrorResponse> invalidImage() { return error(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "The uploaded image is invalid"); }

    @ExceptionHandler(ImageTooLargeException.class)
    ResponseEntity<ApiErrorResponse> tooLarge() { return error(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "The uploaded image exceeds 5 MiB"); }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiErrorResponse> requestTooLarge() { return error(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "The uploaded image exceeds 5 MiB"); }

    @ExceptionHandler(UnsupportedImageMediaTypeException.class)
    ResponseEntity<ApiErrorResponse> unsupported() { return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "The image media type is not supported"); }

    @ExceptionHandler(ImageStorageUnavailableException.class)
    ResponseEntity<ApiErrorResponse> storageUnavailable() { return error(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_STORAGE_UNAVAILABLE", "Image storage is unavailable"); }

    @ExceptionHandler(FoundReportCreationUncertainException.class)
    ResponseEntity<ApiErrorResponse> uncertain() { return error(HttpStatus.SERVICE_UNAVAILABLE, "REPORT_CREATION_UNCERTAIN", "The report creation outcome could not be confirmed"); }

    @ExceptionHandler(FoundReportUpdateUncertainException.class)
    ResponseEntity<ApiErrorResponse> updateUncertain() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "REPORT_UPDATE_UNCERTAIN",
                "The found report update outcome could not be confirmed. Do not repeat the request yet");
    }

    @ExceptionHandler(FoundReportDeletionConflictException.class)
    ResponseEntity<ApiErrorResponse> deletionConflict() {
        return error(HttpStatus.CONFLICT, "REPORT_MODERATION_CONFLICT",
                "The report cannot be deleted because it has moderation history");
    }

    @ExceptionHandler(FoundReportDeletionUncertainException.class)
    ResponseEntity<ApiErrorResponse> deletionUncertain() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "REPORT_DELETION_UNCERTAIN",
                "The report deletion outcome could not be confirmed. Do not repeat the request yet");
    }

    private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message, List.of()));
    }
}
