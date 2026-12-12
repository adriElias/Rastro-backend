package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.post.dto.CreateLostReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateLostReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateLostReportMultipartRequest;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.post.service.CreateLostReportCommand;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportResult;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportService;
import cat.itacademy.rastro.Rastro_backend.image.exception.UnsupportedImageMediaTypeException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Encoding;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.ServletException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/lost-reports")
@Tag(name = "Lost Reports", description = "Lost animal report operations")
public class LostReportController {

    private final LostReportService service;
    private final ObjectMapper objectMapper;
    private static final Set<String> REPORT_FIELDS = Set.of(
            "title", "description", "animalType", "lostAt", "latitude", "longitude",
            "searchRadiusKm", "approxAge", "ageUnit"
    );
    private static final Set<String> FORBIDDEN_FIELDS = Set.of("photoUrl", "photo_url", "publicId", "public_id");

    public LostReportController(
            LostReportService service,
            ObjectMapper objectMapper
    ) {
        this.service = service;
        this.objectMapper = objectMapper;
    }

    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Create a lost animal report",
            security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Lost report created"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid lost report",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ApiErrorResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ApiErrorResponse.class)
                    )
            ),
            @ApiResponse(responseCode = "413", description = "Image exceeds the upload size limit",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "415", description = "Unsupported request or image media type",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "503", description = "Image storage unavailable or report outcome uncertain",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = @Content(
                    mediaType = "multipart/form-data",
                    schema = @Schema(implementation = CreateLostReportMultipartRequest.class),
                    encoding = @Encoding(name = "report", contentType = "application/json")
            )
    )
    public CreateLostReportResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Lost report JSON", required = true,
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = CreateLostReportRequest.class)))
            @RequestPart("report") String reportJson,
            @Parameter(description = "Optional JPEG, PNG or WebP image, up to 5 MiB",
                    content = @Content(mediaType = "application/octet-stream",
                            schema = @Schema(type = "string", format = "binary")))
            @RequestPart(value = "photo", required = false) MultipartFile photo,
            MultipartHttpServletRequest servletRequest
    ) throws ServletException, IOException {
        validatePartCounts(servletRequest);
        CreateLostReportRequest request = parseReport(reportJson);
        UUID userId = UUID.fromString(jwt.getSubject());
        String imageFilename = null;
        String imageContentType = null;
        byte[] imageBytes = null;
        if (photo != null) {
            try {
                imageFilename = photo.getOriginalFilename();
                imageContentType = photo.getContentType();
                imageBytes = photo.getBytes();
            } catch (IOException exception) {
                throw new IllegalArgumentException("Unable to read uploaded image", exception);
            }
        }
        LostReportResult result = service.create(userId, new CreateLostReportCommand(
                request.title(),
                request.description(),
                request.animalType(),
                request.lostAt(),
                request.latitude(),
                request.longitude(),
                request.searchRadiusKm(),
                request.approxAge(),
                request.ageUnit()
        ), imageFilename, imageContentType, imageBytes);
        return CreateLostReportResponse.from(result);
    }

    private CreateLostReportRequest parseReport(String reportJson) {
        try {
            JsonNode node = objectMapper.readTree(reportJson);
            if (node == null || !node.isObject()) {
                throw new IllegalArgumentException("Report part must be a JSON object");
            }
            Collection<String> fields = node.propertyNames();
            for (String field : fields) {
                if (FORBIDDEN_FIELDS.contains(field) || !REPORT_FIELDS.contains(field)) {
                    throw new IllegalArgumentException("Report contains an unsupported field");
                }
            }
            return objectMapper.treeToValue(node, CreateLostReportRequest.class);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Report part is not valid JSON", exception);
        }
    }

    private void validatePartCounts(MultipartHttpServletRequest request) throws ServletException, IOException {
        int reportCount = 0;
        int photoCount = 0;
        java.util.Collection<jakarta.servlet.http.Part> parts = request.getParts();
        if (parts.isEmpty()) {
            int reportFiles = request.getMultiFileMap().getOrDefault("report", java.util.List.of()).size();
            int photoFiles = request.getMultiFileMap().getOrDefault("photo", java.util.List.of()).size();
            if (reportFiles != 1 || photoFiles > 1) {
                throw new IllegalArgumentException("Multipart request must contain one report and at most one photo");
            }
            String reportContentType = request.getMultiFileMap().get("report").getFirst().getContentType();
            if (!isApplicationJson(reportContentType)) {
                throw new UnsupportedImageMediaTypeException();
            }
            return;
        }
        for (jakarta.servlet.http.Part part : parts) {
            if ("report".equals(part.getName())) reportCount++;
            if ("photo".equals(part.getName())) photoCount++;
            if ("report".equals(part.getName()) && !isApplicationJson(part.getContentType())) {
                throw new UnsupportedImageMediaTypeException();
            }
        }
        if (reportCount != 1 || photoCount > 1) {
            throw new IllegalArgumentException("Multipart request must contain one report and at most one photo");
        }
    }

    private boolean isApplicationJson(String contentType) {
        if (contentType == null) {
            return false;
        }
        try {
            MediaType mediaType = MediaType.parseMediaType(contentType);
            if (!"application".equalsIgnoreCase(mediaType.getType())
                    || !"json".equalsIgnoreCase(mediaType.getSubtype())) {
                return false;
            }
            mediaType.getCharset();
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
