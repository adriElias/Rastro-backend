package cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

@RestControllerAdvice
public class MultipartExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(MultipartExceptionHandler.class);

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiErrorResponse> handleUploadTooLarge(
            MaxUploadSizeExceededException exception,
            HttpServletRequest request
    ) throws MaxUploadSizeExceededException {
        rethrowUnlessLostReport(exception, request);
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "The uploaded image exceeds 5 MiB");
    }

    @ExceptionHandler(MultipartException.class)
    ResponseEntity<ApiErrorResponse> handleMalformedMultipart(
            MultipartException exception,
            HttpServletRequest request
    ) throws MultipartException {
        rethrowUnlessLostReport(exception, request);
        if (hasSizeLimitCause(exception)) {
            return error(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "The uploaded image exceeds 5 MiB");
        }
        LOGGER.debug("Multipart request failed", exception);
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "The multipart request is invalid");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ApiErrorResponse> handleMissingPart(
            MissingServletRequestPartException exception,
            HttpServletRequest request
    ) throws MissingServletRequestPartException {
        rethrowUnlessLostReport(exception, request);
        String message = request.getRequestURI() != null && request.getRequestURI().contains("/found-reports/")
                ? "The found report request is invalid" : "The lost report request is invalid";
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> handleUnsupportedRequestType(
            HttpMediaTypeNotSupportedException exception,
            HttpServletRequest request
    ) throws HttpMediaTypeNotSupportedException {
        rethrowUnlessLostReport(exception, request);
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE",
                "The request content type is not supported");
    }

    private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message, List.of()));
    }

    private boolean hasSizeLimitCause(Throwable exception) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            String name = current.getClass().getSimpleName();
            if (current instanceof MaxUploadSizeExceededException
                    || name.contains("FileSizeLimitExceededException")
                    || name.contains("SizeLimitExceededException")) {
                return true;
            }
        }
        return false;
    }

    private <T extends Exception> void rethrowUnlessLostReport(T exception, HttpServletRequest request) throws T {
        String contextPath = request.getContextPath();
        String requestUri = request.getRequestURI();
        String path = requestUri == null ? "" : requestUri.substring(contextPath.length());
        boolean lostCreation = "POST".equalsIgnoreCase(request.getMethod()) && "/api/v1/lost-reports".equals(path);
        boolean foundMultipart = ("POST".equalsIgnoreCase(request.getMethod()) && "/api/v1/found-reports".equals(path))
                || ("PUT".equalsIgnoreCase(request.getMethod()) && path.matches("/api/v1/found-reports/[^/]+"));
        if (!lostCreation && !foundMultipart) throw exception;
    }
}
