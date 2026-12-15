package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(
        description = "Complete multipart lost report state including the photograph action",
        requiredProperties = {
                "title", "description", "animalType", "lostAt", "latitude", "longitude",
                "searchRadiusKm", "approxAge", "ageUnit", "ownerContactAllowed", "photoAction"
        }
)
public record UpdateLostReportRequest(
        String title,
        String description,
        String animalType,
        Instant lostAt,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal searchRadiusKm,
        @JsonDeserialize(using = StrictIntegerDeserializer.class)
        Integer approxAge,
        AgeUnit ageUnit,
        Boolean ownerContactAllowed,
        @Schema(allowableValues = {"KEEP", "REPLACE", "REMOVE"})
        LostReportPhotoAction photoAction
) {
}
