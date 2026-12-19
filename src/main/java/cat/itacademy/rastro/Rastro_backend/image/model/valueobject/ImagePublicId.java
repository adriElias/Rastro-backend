package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import java.util.UUID;
import cat.itacademy.rastro.Rastro_backend.post.entity.PostType;
import java.util.regex.Pattern;

public record ImagePublicId(String value) {

    private static final int MAX_LENGTH = 255;
    private static final Pattern VALID_VALUE = Pattern.compile("[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*");

    public ImagePublicId {
        if (value == null || value.isBlank() || value.length() > MAX_LENGTH
                || !VALID_VALUE.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid image public identifier");
        }
    }

    public static ImagePublicId forLostReport(UUID reportId) {
        if (reportId == null) {
            throw new IllegalArgumentException("Report identifier cannot be null");
        }
        return new ImagePublicId("rastro/lost-reports/" + reportId);
    }

    public static ImagePublicId forFoundReport(UUID reportId) {
        if (reportId == null) {
            throw new IllegalArgumentException("Report identifier cannot be null");
        }
        return new ImagePublicId("rastro/found-reports/" + reportId);
    }

    public static ImagePublicId forLostReportImage(UUID reportId, UUID imageId) {
        if (reportId == null || imageId == null) {
            throw new IllegalArgumentException("Report and image identifiers cannot be null");
        }
        return new ImagePublicId("rastro/lost-reports/" + reportId + "/" + imageId);
    }

    public static ImagePublicId forFoundReportImage(UUID reportId, UUID imageId) {
        if (reportId == null || imageId == null) {
            throw new IllegalArgumentException("Report and image identifiers cannot be null");
        }
        return new ImagePublicId("rastro/found-reports/" + reportId + "/" + imageId);
    }

    public static ImagePublicId managedReportImage(PostType type, UUID reportId, String storedPublicId) {
        if (type == null || reportId == null || storedPublicId == null) return null;
        String prefix = (type == PostType.FOUND ? "rastro/found-reports/" : "rastro/lost-reports/") + reportId;
        if (prefix.equals(storedPublicId)) return new ImagePublicId(storedPublicId);
        String nestedPrefix = prefix + "/";
        if (!storedPublicId.startsWith(nestedPrefix)) return null;
        String imageId = storedPublicId.substring(nestedPrefix.length());
        try {
            UUID parsed = UUID.fromString(imageId);
            return parsed.toString().equals(imageId) ? new ImagePublicId(storedPublicId) : null;
        } catch (IllegalArgumentException invalidId) {
            return null;
        }
    }
}
