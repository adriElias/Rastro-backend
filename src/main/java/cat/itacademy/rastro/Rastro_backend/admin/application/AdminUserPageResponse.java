package cat.itacademy.rastro.Rastro_backend.admin.application;

import java.util.List;

public record AdminUserPageResponse(
        List<AdminUserSummary> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
