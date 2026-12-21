package cat.itacademy.rastro.Rastro_backend.post.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

public record CommunityMapBounds(BigDecimal west, BigDecimal south, BigDecimal east, BigDecimal north) {
    private static final BigDecimal MAX_SPAN = new BigDecimal("2");

    public static CommunityMapBounds parse(String west, String south, String east, String north) {
        Map<String, String> errors = new LinkedHashMap<>();
        BigDecimal parsedWest = coordinate(west, "west", -180, 180, errors);
        BigDecimal parsedSouth = coordinate(south, "south", -90, 90, errors);
        BigDecimal parsedEast = coordinate(east, "east", -180, 180, errors);
        BigDecimal parsedNorth = coordinate(north, "north", -90, 90, errors);

        if (parsedWest != null && parsedEast != null && parsedWest.compareTo(parsedEast) >= 0) {
            errors.put("west", "must be less than east; antimeridian-crossing bounds require separate requests");
        }
        if (parsedSouth != null && parsedNorth != null && parsedSouth.compareTo(parsedNorth) >= 0) {
            errors.put("south", "must be less than north");
        }
        if (parsedWest != null && parsedEast != null && parsedEast.subtract(parsedWest).compareTo(MAX_SPAN) > 0) {
            errors.put("east", "longitude span must not exceed 2 degrees");
        }
        if (parsedSouth != null && parsedNorth != null && parsedNorth.subtract(parsedSouth).compareTo(MAX_SPAN) > 0) {
            errors.put("north", "latitude span must not exceed 2 degrees");
        }
        if (!errors.isEmpty()) throw new InvalidCommunityMapRequestException(errors);
        return new CommunityMapBounds(parsedWest, parsedSouth, parsedEast, parsedNorth);
    }

    private static BigDecimal coordinate(String value, String field, int min, int max, Map<String, String> errors) {
        if (value == null || value.isBlank()) {
            errors.put(field, "is required and must be a finite number");
            return null;
        }
        try {
            BigDecimal coordinate = new BigDecimal(value);
            if (coordinate.compareTo(BigDecimal.valueOf(min)) < 0 || coordinate.compareTo(BigDecimal.valueOf(max)) > 0) {
                errors.put(field, "must be between " + min + " and " + max);
                return null;
            }
            return coordinate;
        } catch (NumberFormatException exception) {
            errors.put(field, "must be a finite number");
            return null;
        }
    }
}
