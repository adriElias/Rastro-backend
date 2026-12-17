package cat.itacademy.rastro.Rastro_backend.post.valueobject;

import java.math.BigDecimal;

public record Coordinates(BigDecimal latitude, BigDecimal longitude) {
    private static final BigDecimal MIN_LATITUDE = new BigDecimal("-90");
    private static final BigDecimal MAX_LATITUDE = new BigDecimal("90");
    private static final BigDecimal MIN_LONGITUDE = new BigDecimal("-180");
    private static final BigDecimal MAX_LONGITUDE = new BigDecimal("180");

    public Coordinates {
        requireValid(latitude, true);
        requireValid(longitude, false);
    }

    public static String latitudeError(BigDecimal value) {
        return validationError(value, MIN_LATITUDE, MAX_LATITUDE);
    }

    public static String longitudeError(BigDecimal value) {
        return validationError(value, MIN_LONGITUDE, MAX_LONGITUDE);
    }

    private static void requireValid(BigDecimal value, boolean latitude) {
        String error = latitude ? latitudeError(value) : longitudeError(value);
        if (error != null) throw new IllegalArgumentException(error);
    }

    private static String validationError(BigDecimal value, BigDecimal minimum, BigDecimal maximum) {
        if (value == null) return "must not be null";
        if (value.compareTo(minimum) < 0 || value.compareTo(maximum) > 0) {
            return "must be between " + minimum + " and " + maximum;
        }
        if (value.stripTrailingZeros().scale() > 6) return "must have at most 6 decimal places";
        return null;
    }
}
