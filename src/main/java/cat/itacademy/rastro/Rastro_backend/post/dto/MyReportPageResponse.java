package cat.itacademy.rastro.Rastro_backend.post.dto;

import java.util.List;

public record MyReportPageResponse(
        List<MyReportResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
