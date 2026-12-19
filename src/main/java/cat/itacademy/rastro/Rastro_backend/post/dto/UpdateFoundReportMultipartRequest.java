package cat.itacademy.rastro.Rastro_backend.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.multipart.MultipartFile;

@Schema(name = "UpdateFoundReportMultipartRequest", description = "Multipart form for updating a found report")
public record UpdateFoundReportMultipartRequest(
        @Schema(implementation = UpdateFoundReportRequest.class, requiredMode = Schema.RequiredMode.REQUIRED)
        String report,
        @Schema(type = "string", format = "binary", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        MultipartFile photo
) {}
