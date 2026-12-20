package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.image.exception.UnsupportedImageMediaTypeException;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateFoundReportMultipartRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateFoundReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateFoundReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportContactResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.EditFoundReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateFoundReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateFoundReportJsonRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.UpdateFoundReportMultipartRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.ReportPhotoAction;
import cat.itacademy.rastro.Rastro_backend.post.service.CreateFoundReportCommand;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportResult;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportService;
import cat.itacademy.rastro.Rastro_backend.post.service.InvalidFoundReportException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportReadService;
import cat.itacademy.rastro.Rastro_backend.post.service.ReportPagination;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportUpdateService;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportUpdateUncertainException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportDeletionService;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Encoding;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.ServletException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.http.CacheControl;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.LinkedHashMap;

@RestController
@RequestMapping("/api/v1/found-reports")
@Tag(name = "Found Reports", description = "Found animal report operations")
public class FoundReportController {
    private static final Set<String> ALLOWED_FIELDS = Set.of("title", "description", "animalType", "foundAt",
            "latitude", "longitude", "searchRadiusKm", "approxAge", "ageUnit", "isSafekeeping", "ownerContactAllowed");
    private final FoundReportService service;
    private final FoundReportReadService readService;
    private final FoundReportUpdateService updateService;
    private final FoundReportDeletionService deletionService;
    private final ObjectMapper objectMapper;

    private static final Set<String> JSON_UPDATE_FIELDS = Set.of("title", "description", "animalType", "foundAt",
            "latitude", "longitude", "searchRadiusKm", "approxAge", "ageUnit", "isSafekeeping", "ownerContactAllowed");
    private static final Set<String> MULTIPART_UPDATE_FIELDS = Set.of("title", "description", "animalType", "foundAt",
            "latitude", "longitude", "searchRadiusKm", "approxAge", "ageUnit", "isSafekeeping", "ownerContactAllowed", "photoAction");

    public FoundReportController(FoundReportService service, FoundReportReadService readService,
                                 FoundReportUpdateService updateService, FoundReportDeletionService deletionService,
                                 ObjectMapper objectMapper) {
        this.service = service;
        this.readService = readService;
        this.updateService = updateService;
        this.deletionService = deletionService;
        this.objectMapper = objectMapper;
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an owned active found report", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Found report deleted"),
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
    @Operation(summary = "Get editable data for an owned active found report", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Owner-only edit data"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Report not found or not editable by this user")})
    public ResponseEntity<EditFoundReportResponse> getForEdit(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(updateService.getForEdit(id, ownerId));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update an owned active found report", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Updated public found report"),
            @ApiResponse(responseCode = "400", description = "Invalid report"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Report not found or not owned by this user"),
            @ApiResponse(responseCode = "413", description = "Image exceeds 5 MiB"),
            @ApiResponse(responseCode = "415", description = "Unsupported media type"),
            @ApiResponse(responseCode = "503", description = "Image storage unavailable or update outcome uncertain")})
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = {
            @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = UpdateFoundReportJsonRequest.class)),
            @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(implementation = UpdateFoundReportMultipartRequest.class),
                    encoding = @Encoding(name = "report", contentType = MediaType.APPLICATION_JSON_VALUE))})
    public FoundReportResponse updateJson(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                          @RequestBody String requestJson) {
        UpdateFoundReportRequest request = parseUpdateRequest(requestJson, false);
        updateService.update(id, UUID.fromString(jwt.getSubject()), request, null, null, null);
        return readService.get(id, UUID.fromString(jwt.getSubject()));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(hidden = true)
    public FoundReportResponse updateMultipart(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
            @RequestPart("report") String reportJson,
            @RequestPart(value = "photo", required = false) MultipartFile photo,
            MultipartHttpServletRequest servletRequest) throws ServletException, IOException {
        validateUpdatePartCounts(servletRequest);
        UpdateFoundReportRequest request = parseUpdateRequest(reportJson, true);
        String filename = null;
        String contentType = null;
        byte[] bytes = null;
        if (photo != null) {
            filename = photo.getOriginalFilename();
            contentType = photo.getContentType();
            try { bytes = photo.getBytes(); }
            catch (IOException exception) { throw new IllegalArgumentException("Unable to read uploaded image", exception); }
        }
        UUID ownerId = UUID.fromString(jwt.getSubject());
        updateService.update(id, ownerId, request, filename, contentType, bytes);
        return readService.get(id, ownerId);
    }

    private UpdateFoundReportRequest parseUpdateRequest(String json, boolean multipart) {
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node == null || !node.isObject()) throw new IllegalArgumentException("Update request must be a JSON object");
            Set<String> allowed = multipart ? MULTIPART_UPDATE_FIELDS : JSON_UPDATE_FIELDS;
            for (String field : node.propertyNames()) {
                if (!allowed.contains(field)) throw new IllegalArgumentException("Update request contains a protected or unsupported field");
            }
            Map<String, String> missing = new LinkedHashMap<>();
            for (String field : allowed) if (!node.has(field)) missing.put(field, "must be provided in a complete update request");
            if (!missing.isEmpty()) throw new InvalidFoundReportException(missing);
            for (String field : Set.of("isSafekeeping", "ownerContactAllowed")) {
                if (!node.get(field).isBoolean()) throw new InvalidFoundReportException(Map.of(field, "must be a boolean"));
            }
            UpdateFoundReportRequest parsed = objectMapper.treeToValue(node, UpdateFoundReportRequest.class);
            if (multipart) return parsed;
            return new UpdateFoundReportRequest(parsed.title(), parsed.description(), parsed.animalType(), parsed.foundAt(),
                    parsed.latitude(), parsed.longitude(), parsed.searchRadiusKm(), parsed.approxAge(), parsed.ageUnit(),
                    parsed.isSafekeeping(), parsed.ownerContactAllowed(), ReportPhotoAction.KEEP);
        } catch (tools.jackson.core.JacksonException exception) {
            throw new IllegalArgumentException("Update request is not valid JSON", exception);
        }
    }

    private void validateUpdatePartCounts(MultipartHttpServletRequest request) throws ServletException, IOException {
        Collection<jakarta.servlet.http.Part> parts = request.getParts();
        int reports = 0;
        int photos = 0;
        if (parts.isEmpty()) {
            Map<String, java.util.List<MultipartFile>> files = request.getMultiFileMap();
            if (files.keySet().stream().anyMatch(name -> !Set.of("report", "photo").contains(name))
                    || files.getOrDefault("report", java.util.List.of()).size() != 1
                    || files.getOrDefault("photo", java.util.List.of()).size() > 1) {
                throw new IllegalArgumentException("Multipart request must contain one report and at most one photo");
            }
            requireJson(files.get("report").getFirst().getContentType());
            return;
        }
        for (jakarta.servlet.http.Part part : parts) {
            if (!Set.of("report", "photo").contains(part.getName())) throw new IllegalArgumentException("Unexpected multipart part");
            if ("report".equals(part.getName())) { reports++; requireJson(part.getContentType()); }
            else photos++;
        }
        if (reports != 1 || photos > 1) throw new IllegalArgumentException("Multipart request must contain one report and at most one photo");
    }

    @GetMapping
    @Operation(summary = "List active found reports")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Paginated active found reports"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination parameters")})
    public ResponseEntity<FoundReportPageResponse> list(
            @RequestParam(defaultValue = "0") String page,
            @RequestParam(defaultValue = "12") String size,
            @AuthenticationPrincipal Jwt jwt) {
        UUID viewerId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(readService.list(ReportPagination.page(page), ReportPagination.size(size), viewerId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an active found report")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Active found report"),
            @ApiResponse(responseCode = "404", description = "Found report not found")})
    public ResponseEntity<FoundReportResponse> get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        UUID viewerId = jwt == null ? null : UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(readService.get(id, viewerId));
    }

    @GetMapping("/{id}/contact")
    @Operation(summary = "Get consented reporter phone number", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Phone number, null unless explicitly consented"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Found report not found")})
    public ResponseEntity<FoundReportContactResponse> getContact(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(readService.getContact(id));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a found animal report", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Found report created"),
            @ApiResponse(responseCode = "400", description = "Invalid found report", content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "413", description = "Image exceeds 5 MiB"),
            @ApiResponse(responseCode = "415", description = "Unsupported media type"),
            @ApiResponse(responseCode = "503", description = "Image storage unavailable or creation outcome uncertain")
    })
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @Content(
            mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
            schema = @Schema(implementation = CreateFoundReportMultipartRequest.class),
            encoding = @Encoding(name = "report", contentType = MediaType.APPLICATION_JSON_VALUE)))
    public CreateFoundReportResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Found report JSON", required = true,
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = CreateFoundReportRequest.class)))
            @RequestPart("report") String reportJson,
            @Parameter(description = "Optional JPEG, PNG or WebP image up to 5 MiB",
                    content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                            schema = @Schema(type = "string", format = "binary")))
            @RequestPart(value = "photo", required = false) MultipartFile photo,
            MultipartHttpServletRequest servletRequest
    ) throws ServletException, IOException {
        validatePartCounts(servletRequest);
        CreateFoundReportRequest request = parseReport(reportJson);
        if (request.isSafekeeping() == null) {
            throw new InvalidFoundReportException(Map.of("isSafekeeping", "must be explicitly provided as a boolean"));
        }
        UUID userId = UUID.fromString(jwt.getSubject());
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
        FoundReportResult result = service.create(userId,
                new CreateFoundReportCommand(request.title(), request.description(), request.animalType(),
                        request.foundAt(), request.latitude(), request.longitude(), request.searchRadiusKm(),
                        request.approxAge(), request.ageUnit(), request.isSafekeeping()),
                filename, contentType, imageBytes, Boolean.TRUE.equals(request.ownerContactAllowed()));
        return CreateFoundReportResponse.from(result);
    }

    private CreateFoundReportRequest parseReport(String reportJson) {
        try {
            JsonNode node = objectMapper.readTree(reportJson);
            if (node == null || !node.isObject()) throw new IllegalArgumentException("Report part must be a JSON object");
            Collection<String> fields = node.propertyNames();
            for (String field : fields) {
                if (!ALLOWED_FIELDS.contains(field)) throw new IllegalArgumentException("Report contains an unsupported field");
            }
            if (node.has("isSafekeeping") && !node.get("isSafekeeping").isBoolean()) {
                throw new InvalidFoundReportException(Map.of("isSafekeeping", "must be a boolean"));
            }
            return objectMapper.treeToValue(node, CreateFoundReportRequest.class);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Report part is not valid JSON", exception);
        }
    }

    private void validatePartCounts(MultipartHttpServletRequest request) throws ServletException, IOException {
        Collection<jakarta.servlet.http.Part> parts = request.getParts();
        if (parts.isEmpty()) {
            Map<String, java.util.List<MultipartFile>> files = request.getMultiFileMap();
            if (files.keySet().stream().anyMatch(name -> !Set.of("report", "photo").contains(name))) {
                throw new IllegalArgumentException("Multipart request contains an unsupported part");
            }
            if (files.getOrDefault("report", java.util.List.of()).size() != 1
                    || files.getOrDefault("photo", java.util.List.of()).size() > 1) {
                throw new IllegalArgumentException("Multipart request must contain one report and at most one photo");
            }
            requireJson(files.get("report").getFirst().getContentType());
            return;
        }
        int reports = 0;
        int photos = 0;
        for (jakarta.servlet.http.Part part : parts) {
            if (!Set.of("report", "photo").contains(part.getName())) throw new IllegalArgumentException("Multipart request contains an unsupported part");
            if ("report".equals(part.getName())) {
                reports++;
                requireJson(part.getContentType());
            } else photos++;
        }
        if (reports != 1 || photos > 1) throw new IllegalArgumentException("Multipart request must contain one report and at most one photo");
    }

    private void requireJson(String contentType) {
        if (contentType == null) throw new UnsupportedImageMediaTypeException();
        try {
            MediaType type = MediaType.parseMediaType(contentType);
            if (!MediaType.APPLICATION_JSON.isCompatibleWith(type)) throw new UnsupportedImageMediaTypeException();
        } catch (IllegalArgumentException invalidType) {
            throw new UnsupportedImageMediaTypeException();
        }
    }
}
