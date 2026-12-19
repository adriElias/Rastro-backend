package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.image.exception.UnsupportedImageMediaTypeException;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateFoundReportMultipartRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateFoundReportRequest;
import cat.itacademy.rastro.Rastro_backend.post.dto.CreateFoundReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportContactResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.dto.FoundReportResponse;
import cat.itacademy.rastro.Rastro_backend.post.service.CreateFoundReportCommand;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportResult;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportService;
import cat.itacademy.rastro.Rastro_backend.post.service.InvalidFoundReportException;
import cat.itacademy.rastro.Rastro_backend.post.service.FoundReportReadService;
import cat.itacademy.rastro.Rastro_backend.post.service.ReportPagination;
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

@RestController
@RequestMapping("/api/v1/found-reports")
@Tag(name = "Found Reports", description = "Found animal report operations")
public class FoundReportController {
    private static final Set<String> ALLOWED_FIELDS = Set.of("title", "description", "animalType", "foundAt",
            "latitude", "longitude", "searchRadiusKm", "approxAge", "ageUnit", "isSafekeeping", "ownerContactAllowed");
    private final FoundReportService service;
    private final FoundReportReadService readService;
    private final ObjectMapper objectMapper;

    public FoundReportController(FoundReportService service, FoundReportReadService readService, ObjectMapper objectMapper) {
        this.service = service;
        this.readService = readService;
        this.objectMapper = objectMapper;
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
