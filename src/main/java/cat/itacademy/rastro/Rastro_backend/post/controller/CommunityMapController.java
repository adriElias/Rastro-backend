package cat.itacademy.rastro.Rastro_backend.post.controller;

import cat.itacademy.rastro.Rastro_backend.post.dto.CommunityMapReportsResponse;
import cat.itacademy.rastro.Rastro_backend.post.service.CommunityMapReadService;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/community-map")
@Tag(name = "Community Map", description = "Public approximate geographical report data for the community map")
public class CommunityMapController {
    private final CommunityMapReadService readService;

    public CommunityMapController(CommunityMapReadService readService) {
        this.readService = readService;
    }

    @GetMapping("/reports")
    @Operation(summary = "List active reports in a geographical viewport",
            description = "Returns up to 200 active LOST and FOUND reports inside one non-wrapping viewport. " +
                    "Each latitude and longitude span must be no greater than 2 degrees. " +
                    "Markers represent approximate reported locations, not live animal GPS positions. " +
                    "Bounds crossing the antimeridian must be sent as separate valid requests. Results use " +
                    "the same two-decimal HALF_UP public coordinates as report details; filtering is applied " +
                    "to those approximate coordinates before the database result limit. At most 200 results " +
                    "are returned; limitReached is true when additional matching reports exist.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Up to 200 active reports and whether additional matches exist",
                    content = @Content(schema = @Schema(implementation = CommunityMapReportsResponse.class))),
            @ApiResponse(responseCode = "400", description = "Missing or invalid bounds or unsupported type",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<CommunityMapReportsResponse> reports(
            @Parameter(description = "Inclusive western longitude; finite value from -180 to 180", required = true)
            @RequestParam(name = "west", required = false) String west,
            @Parameter(description = "Inclusive southern latitude; finite value from -90 to 90", required = true)
            @RequestParam(name = "south", required = false) String south,
            @Parameter(description = "Inclusive eastern longitude; finite value from -180 to 180", required = true)
            @RequestParam(name = "east", required = false) String east,
            @Parameter(description = "Inclusive northern latitude; finite value from -90 to 90", required = true)
            @RequestParam(name = "north", required = false) String north,
            @Parameter(description = "Optional report type filter: LOST or FOUND; omitted returns both")
            @RequestParam(name = "type", required = false) String type
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(readService.list(west, south, east, north, type));
    }
}
