package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import java.math.BigDecimal;

public record SearchRadius(BigDecimal kilometers) {
    private static final BigDecimal MAX_KILOMETERS = new BigDecimal("50");

    public SearchRadius {
        if (kilometers == null) throw new IllegalArgumentException("searchRadiusKm cannot be null");
        String error = validationError(kilometers);
        if (error != null) throw new IllegalArgumentException(error);
    }

    public static String validationError(BigDecimal kilometers) {
        if (kilometers == null) return null;
        if (kilometers.compareTo(BigDecimal.ZERO) <= 0 || kilometers.compareTo(MAX_KILOMETERS) > 0) {
            return "must be greater than 0 and at most 50";
        }
        if (kilometers.stripTrailingZeros().scale() > 2) return "must have at most 2 decimal places";
        return null;
    }
}
