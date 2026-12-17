package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Information required to create a found animal report", requiredProperties = {
        "title", "description", "animalType", "foundAt", "latitude", "longitude", "searchRadiusKm", "isSafekeeping"
})
public record CreateFoundReportRequest(
        String title,
        String description,
        String animalType,
        Instant foundAt,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal searchRadiusKm,
        @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer approxAge,
        AgeUnit ageUnit,
        Boolean isSafekeeping,
        Boolean ownerContactAllowed
) {}
