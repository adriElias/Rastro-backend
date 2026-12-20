package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import cat.itacademy.rastro.Rastro_backend.post.entity.AgeUnit;

import java.util.LinkedHashMap;
import java.util.Map;

public record ApproximateAge(Integer value, AgeUnit unit) {
    private static final String YEARS_ERROR = "Age must be a whole number between 1 and 40 years.";
    private static final String MONTHS_ERROR = "Age must be a whole number between 1 and 480 months.";

    public ApproximateAge {
        if (value == null || unit == null) {
            throw new IllegalArgumentException("approxAge and ageUnit must be provided together");
        }
        String validationError = validationErrors(value, unit).get("approxAge");
        if (validationError != null) throw new IllegalArgumentException(validationError);
    }

    public static Map<String, String> validationErrors(Integer value, AgeUnit unit) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (value != null && unit == null) {
            errors.put("ageUnit", "must be provided together with approxAge");
        } else if (value == null && unit != null) {
            errors.put("approxAge", "must be provided together with ageUnit");
        } else if (value != null && unit != null) {
            int maximum = unit == AgeUnit.YEARS ? 40 : 480;
            if (value < 1 || value > maximum) {
                errors.put("approxAge", unit == AgeUnit.YEARS ? YEARS_ERROR : MONTHS_ERROR);
            }
        }
        return errors;
    }
}
