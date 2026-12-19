package cat.itacademy.rastro.Rastro_backend.post.dto;

import java.util.List;

public record FoundReportPageResponse(
        List<FoundReportResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {}
