package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.post.dto.CreateLostReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateLostReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateLostReportMultipartRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportContactResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.EditLostReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateLostReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateLostReportJsonRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.LostReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateLostReportMultipartRequest;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.post.service.CreateLostReportCommand;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportResult;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportService;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportReadService;
import cat.itacademy.rastro.Rastro_backend.post.service.InvalidLostReportException;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportUpdateService;
import cat.itacademy.rastro.Rastro_backend.post.service.LostReportDeletionService;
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
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
import java.util.Map;

@RestController
@RequestMapping("/api/v1/lost-reports")
@Tag(name = "Lost Reports", description = "Lost animal report operations")
public class LostReportController {

    private final LostReportService service;
    private final LostReportReadService readService;
    private final LostReportUpdateService updateService;
    private final LostReportDeletionService deletionService;
    private final ObjectMapper objectMapper;
    private static final Set<String> REPORT_FIELDS = Set.of(
            "title", "description", "animalType", "lostAt", "latitude", "longitude",
            "searchRadiusKm", "approxAge", "ageUnit", "ownerContactAllowed"
    );
    private static final Set<String> FORBIDDEN_FIELDS = Set.of("photoUrl", "photo_url", "publicId", "public_id");
    private static final Set<String> UPDATE_FIELDS = Set.of(
            "title", "description", "animalType", "lostAt", "latitude", "longitude",
            "searchRadiusKm", "approxAge", "ageUnit", "ownerContactAllowed"
    );
    private static final Set<String> MULTIPART_UPDATE_FIELDS = Set.of(
            "title", "description", "animalType", "lostAt", "latitude", "longitude",
            "searchRadiusKm", "approxAge", "ageUnit", "ownerContactAllowed", "photoAction"
    );

    public LostReportController(
            LostReportService service,
            LostReportReadService readService,
            LostReportUpdateService updateService,
            LostReportDeletionService deletionService,
            ObjectMapper objectMapper
    ) {
        this.service = service;
        this.readService = readService;
        this.updateService = updateService;
        this.deletionService = deletionService;
        this.objectMapper = objectMapper;
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an owned active lost report", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Lost report deleted"),
            @ApiResponse(responseCode = "400", description = "Malformed report identifier"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Report not found or not owned by this user"),
            @ApiResponse(responseCode = "409", description = "Moderation history prevents deletion"),
            @ApiResponse(responseCode = "503", description = "Deletion outcome could not be confirmed")
    })
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        deletionService.delete(id, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/edit")
    @Operation(summary = "Get editable data for an owned lost report", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Owner-only edit data"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Report not found or not editable by this user")
    })
    public ResponseEntity<EditLostReportResponse> getForEdit(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(updateService.getForEdit(id, ownerId));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update an owned lost report", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Updated lost report"),
            @ApiResponse(responseCode = "400", description = "Invalid request"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Report not found or not owned by this user"),
            @ApiResponse(responseCode = "503", description = "The update outcome could not be confirmed")
    })
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            content = {
                    @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = UpdateLostReportJsonRequest.class)
                    ),
                    @Content(
                            mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(implementation = UpdateLostReportMultipartRequest.class),
                            encoding = @Encoding(name = "report", contentType = MediaType.APPLICATION_JSON_VALUE)
                    )
            }
    )
    public LostReportResponse update(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody String requestJson
    ) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        updateService.update(id, ownerId, parseUpdateRequest(requestJson, false));
        return readService.get(id, ownerId);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(hidden = true)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Updated lost report"),
            @ApiResponse(responseCode = "400", description = "Invalid report or photograph"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Report not found or not owned by this user"),
            @ApiResponse(responseCode = "503", description = "Image storage unavailable or update outcome uncertain")
    })
    public LostReportResponse updateMultipart(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Complete editable report JSON including photoAction", required = true,
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = UpdateLostReportRequest.class)))
            @RequestPart("report") String reportJson,
            @Parameter(description = "Required only when photoAction is REPLACE",
                    content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                            schema = @Schema(type = "string", format = "binary")))
            @RequestPart(value = "photo", required = false) MultipartFile photo,
            MultipartHttpServletRequest servletRequest
    ) throws ServletException, IOException {
        validatePartCounts(servletRequest);
        UpdateLostReportRequest request = parseUpdateRequest(reportJson, true);
        UUID ownerId = UUID.fromString(jwt.getSubject());
        String filename = null;
        String contentType = null;
        byte[] imageBytes = null;
        if (photo != null) {
            try {
                filename = photo.getOriginalFilename();
                contentType = photo.getContentType();
                imageBytes = photo.getBytes();
            } catch (IOException exception) {
                throw new IllegalArgumentException("Unable to read uploaded image", exception);
            }
        }
        updateService.update(id, ownerId, request, filename, contentType, imageBytes);
        return readService.get(id, ownerId);
    }

    private UpdateLostReportRequest parseUpdateRequest(String json, boolean multipart) {
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node == null || !node.isObject()) {
                throw new IllegalArgumentException("Update request must be a JSON object");
            }
            Collection<String> fields = node.propertyNames();
            Set<String> allowedFields = multipart ? MULTIPART_UPDATE_FIELDS : UPDATE_FIELDS;
            for (String field : fields) {
                if (!allowedFields.contains(field)) {
                    throw new IllegalArgumentException("Update request contains a protected or unsupported field");
                }
            }
            Map<String, String> missingFields = new java.util.LinkedHashMap<>();
            for (String field : allowedFields) {
                if (!node.has(field)) missingFields.put(field, "must be provided in a complete update request");
            }
            if (!missingFields.isEmpty()) throw new InvalidLostReportException(missingFields);
            if (!node.get("ownerContactAllowed").isBoolean()) {
                throw new InvalidLostReportException(Map.of("ownerContactAllowed", "must be a boolean"));
            }
            UpdateLostReportRequest parsed = objectMapper.treeToValue(node, UpdateLostReportRequest.class);
            if (multipart) return parsed;
            return new UpdateLostReportRequest(
                    parsed.title(), parsed.description(), parsed.animalType(), parsed.lostAt(),
                    parsed.latitude(), parsed.longitude(), parsed.searchRadiusKm(), parsed.approxAge(),
                    parsed.ageUnit(), parsed.ownerContactAllowed(), LostReportPhotoAction.KEEP
            );
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Update request is not valid JSON", exception);
        }
    }

    @GetMapping
    @Operation(summary = "List active lost reports")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated active lost reports"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination parameters")
    })
    public ResponseEntity<LostReportPageResponse> list(
            @RequestParam(defaultValue = "0") String page,
            @RequestParam(defaultValue = "12") String size,
            @AuthenticationPrincipal Jwt jwt
    ) {
        int pageNumber = parsePage(page);
        int pageSize = parseSize(size);
        UUID viewerId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(readService.list(pageNumber, pageSize, viewerId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an active lost report")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Active lost report"),
            @ApiResponse(responseCode = "404", description = "Report not found")
    })
    public ResponseEntity<LostReportResponse> get(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID viewerId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(readService.get(id, viewerId));
    }

    @GetMapping("/{id}/contact")
    @Operation(summary = "Get owner contact information", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Owner contact, null unless explicit consent is available"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Report not found")
    })
    public ResponseEntity<LostReportContactResponse> getContact(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(readService.getContact(id));
    }

    private int parsePage(String value) {
        try {
            int page = Integer.parseInt(value);
            if (page < 0) throw new NumberFormatException();
            return page;
        } catch (NumberFormatException exception) {
            throw new InvalidLostReportException(Map.of("page", "must be a non-negative integer"));
        }
    }

    private int parseSize(String value) {
        try {
            int size = Integer.parseInt(value);
            if (size < 1 || size > LostReportReadService.MAX_PAGE_SIZE) throw new NumberFormatException();
            return size;
        } catch (NumberFormatException exception) {
            throw new InvalidLostReportException(Map.of("size", "must be between 1 and 50"));
        }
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
        ), imageFilename, imageContentType, imageBytes, Boolean.TRUE.equals(request.ownerContactAllowed()));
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
            if (request.getMultiFileMap().keySet().stream()
                    .anyMatch(name -> !Set.of("report", "photo").contains(name))) {
                throw new IllegalArgumentException("Multipart request contains an unsupported part");
            }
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
            if (!Set.of("report", "photo").contains(part.getName())) {
                throw new IllegalArgumentException("Multipart request contains an unsupported part");
            }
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
