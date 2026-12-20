package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.post.dto.MyReportPageResponse;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import cat.itacademy.rastro.Rastro_backend.post.service.MyReportReadService;
import cat.itacademy.rastro.Rastro_backend.post.service.ReportPagination;
import cat.itacademy.rastro.Rastro_backend.post.service.ReportPaginationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Authenticated report operations")
public class MyReportsController {
    private final MyReportReadService readService;

    public MyReportsController(MyReportReadService readService) {
        this.readService = readService;
    }

    @GetMapping("/me")
    @Operation(summary = "List the authenticated user's active reports",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated active reports owned by the authenticated user"),
            @ApiResponse(responseCode = "400", description = "Invalid report type or pagination parameters"),
            @ApiResponse(responseCode = "401", description = "Authentication required")
    })
    public ResponseEntity<MyReportPageResponse> list(
            @Parameter(description = "Optional report type filter", example = "LOST")
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") String page,
            @RequestParam(defaultValue = "12") String size,
            @AuthenticationPrincipal Jwt jwt
    ) {
        PostType postType = parseType(type);
        MyReportPageResponse response = readService.list(
                UUID.fromString(jwt.getSubject()), postType,
                ReportPagination.page(page), ReportPagination.size(size));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    }

    private PostType parseType(String type) {
        if (type == null) return null;
        try {
            return PostType.valueOf(type);
        } catch (IllegalArgumentException exception) {
            throw new ReportPaginationException("type", "must be LOST or FOUND");
        }
    }
}
