package cat.itacademy.rastro.Rastro_backend.post.dto;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Complete JSON FOUND report update; the photograph is kept", requiredProperties = {
        "title", "description", "animalType", "foundAt", "latitude", "longitude", "searchRadiusKm",
        "approxAge", "ageUnit", "isSafekeeping", "ownerContactAllowed"
})
public record UpdateFoundReportJsonRequest(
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
