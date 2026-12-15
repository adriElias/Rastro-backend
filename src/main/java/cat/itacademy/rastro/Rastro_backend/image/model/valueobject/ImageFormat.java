package cat.itacademy.rastro.Rastro_backend.image.model.valueobject;

import java.util.Locale;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

public enum ImageFormat {
    JPEG("image/jpeg", "jpg", Set.of("jpeg"), Set.of("jpeg", "jpg")),
    PNG("image/png", "png", Set.of(), Set.of("png")),
    WEBP("image/webp", "webp", Set.of(), Set.of("webp"));

    private final String mimeType;
    private final String canonicalExtension;
    private final Set<String> extensionAliases;
    private final Set<String> readerFormats;

    ImageFormat(
            String mimeType,
            String canonicalExtension,
            Set<String> extensionAliases,
            Set<String> readerFormats
    ) {
        this.mimeType = mimeType;
        this.canonicalExtension = canonicalExtension;
        this.extensionAliases = extensionAliases;
        this.readerFormats = readerFormats;
    }

    public String mimeType() {
        return mimeType;
    }

    public String canonicalExtension() {
        return canonicalExtension;
    }

    public boolean matchesReaderFormat(String format) {
        return format != null && readerFormats.contains(format.toLowerCase(Locale.ROOT));
    }

    public static Optional<ImageFormat> fromExtension(String extension) {
        if (extension == null) {
            return Optional.empty();
        }
        String normalized = extension.toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(format -> format.canonicalExtension.equals(normalized)
                        || format.extensionAliases.contains(normalized))
                .findFirst();
    }

    public static Optional<ImageFormat> fromMimeType(String mimeType) {
        if (mimeType == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(format -> format.mimeType.equalsIgnoreCase(mimeType))
                .findFirst();
    }
}
