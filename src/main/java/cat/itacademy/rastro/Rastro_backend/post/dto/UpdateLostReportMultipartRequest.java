package cat.itacademy.rastro.Rastro_backend.post.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.multipart.MultipartFile;

@Schema(description = "Multipart lost report update request")
public record UpdateLostReportMultipartRequest(
        @Schema(description = "Complete editable report JSON including photoAction", implementation = UpdateLostReportRequest.class)
        String report,
        @Schema(description = "Required only when photoAction is REPLACE", format = "binary")
        MultipartFile photo
) {
}
