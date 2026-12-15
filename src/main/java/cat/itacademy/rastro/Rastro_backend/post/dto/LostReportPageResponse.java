package cat.itacademy.rastro.Rastro_backend.post.dto;

import java.util.List;

public record LostReportPageResponse(
        List<LostReportResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
