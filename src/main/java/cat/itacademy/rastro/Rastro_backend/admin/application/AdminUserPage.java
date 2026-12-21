package cat.itacademy.rastro.Rastro_backend.admin.application;

import java.util.List;

public record AdminUserPage(List<AdminUserSummary> content, long totalElements) {
}
