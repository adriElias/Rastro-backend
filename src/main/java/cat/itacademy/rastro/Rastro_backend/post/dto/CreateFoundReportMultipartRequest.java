package cat.itacademy.rastro.Rastro_backend.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.multipart.MultipartFile;

@Schema(name = "CreateFoundReportMultipartRequest", description = "Multipart form for creating a found report")
public record CreateFoundReportMultipartRequest(
        @Schema(implementation = CreateFoundReportRequest.class, requiredMode = Schema.RequiredMode.REQUIRED)
        String report,
        @Schema(type = "string", format = "binary", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        MultipartFile photo
) {}
