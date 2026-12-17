package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;

import java.util.LinkedHashMap;
import java.util.Map;

public record ApproximateAge(Integer value, AgeUnit unit) {
    public ApproximateAge {
        if (value == null || unit == null) {
            throw new IllegalArgumentException("approxAge and ageUnit must be provided together");
        }
        if (value <= 0) {
            throw new IllegalArgumentException("approxAge must be a positive integer");
        }
    }

    public static Map<String, String> validationErrors(Integer value, AgeUnit unit) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (value != null && unit == null) {
            errors.put("ageUnit", "must be provided together with approxAge");
        } else if (value == null && unit != null) {
            errors.put("approxAge", "must be provided together with ageUnit");
        } else if (value != null && value <= 0) {
            errors.put("approxAge", "must be a positive integer");
        }
        return errors;
    }
}
