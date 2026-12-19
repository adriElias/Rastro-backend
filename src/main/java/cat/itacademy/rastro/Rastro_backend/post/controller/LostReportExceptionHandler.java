package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.post.service.InvalidLostReportException;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportCreationUncertainException;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportNotFoundException;
import cat.itacademy.rastro.Rastro_backend.post.service.ReportPaginationException;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportUpdateUncertainException;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportDeletionConflictException;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportDeletionUncertainException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageTooLargeException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidImageException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageStorageUnavailableException;
import cat.itacademy.rastro.Rastro_backend.image.exception.UnsupportedImageMediaTypeException;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.FieldErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@RestControllerAdvice(assignableTypes = LostReportController.class)
public class LostReportExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(LostReportExceptionHandler.class);

    @ExceptionHandler(InvalidLostReportException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidReport(InvalidLostReportException exception) {
        List<FieldErrorResponse> fieldErrors = exception.fieldErrors().entrySet().stream()
                .map(entry -> new FieldErrorResponse(entry.getKey(), entry.getValue()))
                .toList();
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "INVALID_REQUEST",
                exception.getMessage(),
                fieldErrors
        ));
    }

    @ExceptionHandler(ReportPaginationException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidPagination(ReportPaginationException exception) {
        List<FieldErrorResponse> fieldErrors = exception.fieldErrors().entrySet().stream()
                .map(entry -> new FieldErrorResponse(entry.getKey(), entry.getValue())).toList();
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                "INVALID_REQUEST", "The lost report request is invalid", fieldErrors));
    }

    @ExceptionHandler(LostReportNotFoundException.class)
    ResponseEntity<ApiErrorResponse> handleMissingReport() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiErrorResponse(
                "REPORT_NOT_FOUND", "The lost report was not found", List.of()
        ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadableRequest() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiErrorResponse(
                "INVALID_REQUEST",
                "The lost report request is invalid",
                List.of()
        ));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidPathParameter() {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The lost report request is invalid");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiErrorResponse> handleBadMultipartRequest(IllegalArgumentException exception) {
        LOGGER.debug("Invalid multipart lost report request", exception);
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The lost report request is invalid");
    }

    @ExceptionHandler(InvalidImageException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidImage() {
        return error(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "The uploaded image is invalid");
    }

    @ExceptionHandler(ImageTooLargeException.class)
    ResponseEntity<ApiErrorResponse> handleImageTooLarge() {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "The uploaded image exceeds 5 MiB");
    }

    @ExceptionHandler(UnsupportedImageMediaTypeException.class)
    ResponseEntity<ApiErrorResponse> handleUnsupportedImageType() {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "The image media type is not supported");
    }

    @ExceptionHandler(ImageStorageUnavailableException.class)
    ResponseEntity<ApiErrorResponse> handleStorageUnavailable() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_STORAGE_UNAVAILABLE", "Image storage is unavailable");
    }

    @ExceptionHandler(LostReportCreationUncertainException.class)
    ResponseEntity<ApiErrorResponse> handleUncertainCreation() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "REPORT_CREATION_UNCERTAIN",
                "The report creation outcome could not be confirmed");
    }

    @ExceptionHandler(LostReportUpdateUncertainException.class)
    ResponseEntity<ApiErrorResponse> handleUncertainUpdate(LostReportUpdateUncertainException exception) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "REPORT_UPDATE_UNCERTAIN", exception.getMessage());
    }

    @ExceptionHandler(LostReportDeletionConflictException.class)
    ResponseEntity<ApiErrorResponse> handleDeletionConflict() {
        return error(HttpStatus.CONFLICT, "REPORT_MODERATION_CONFLICT",
                "The report cannot be deleted because it has moderation history");
    }

    @ExceptionHandler(LostReportDeletionUncertainException.class)
    ResponseEntity<ApiErrorResponse> handleUncertainDeletion() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "REPORT_DELETION_UNCERTAIN",
                "The report deletion outcome could not be confirmed. Do not repeat the request yet");
    }

    private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message, List.of()));
    }
}
