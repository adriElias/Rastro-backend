package cat.itacademy.rastro.Rastro_backend.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Community map reports; reports are limited to 200 and coordinates are approximate public locations")
public record CommunityMapReportsResponse(List<CommunityMapReportResponse> reports, boolean limitReached) {}
