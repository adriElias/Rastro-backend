package cat.itacademy.rastro.Rastro_backend.image.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cloudinary")
public record CloudinaryProperties(
        String cloudName,
        String apiKey,
        String apiSecret,
        int uploadDeleteTimeoutMs,
        int connectionRequestTimeoutMs,
        int connectTimeoutMs,
        int readTimeoutMs
) {

    public CloudinaryProperties {
        requireConfigured(cloudName, "cloudName");
        requireConfigured(apiKey, "apiKey");
        requireConfigured(apiSecret, "apiSecret");
        toSeconds(uploadDeleteTimeoutMs, "uploadDeleteTimeoutMs");
        toSeconds(connectionRequestTimeoutMs, "connectionRequestTimeoutMs");
        toSeconds(connectTimeoutMs, "connectTimeoutMs");
        toSeconds(readTimeoutMs, "readTimeoutMs");
    }

    public int uploadDeleteTimeoutSeconds() {
        return toSeconds(uploadDeleteTimeoutMs, "uploadDeleteTimeoutMs");
    }

    public int connectionRequestTimeoutSeconds() {
        return toSeconds(connectionRequestTimeoutMs, "connectionRequestTimeoutMs");
    }

    public int connectTimeoutSeconds() {
        return toSeconds(connectTimeoutMs, "connectTimeoutMs");
    }

    public int readTimeoutSeconds() {
        return toSeconds(readTimeoutMs, "readTimeoutMs");
    }

    private static void requireConfigured(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Cloudinary property must be configured: " + property);
        }
    }

    private static int toSeconds(int milliseconds, String property) {
        if (milliseconds <= 0) {
            throw new IllegalArgumentException("Cloudinary timeout must be positive: " + property);
        }
        return Math.toIntExact(((long) milliseconds + 999) / 1000);
    }

    @Override
    public String toString() {
        return "CloudinaryProperties[cloudName=" + cloudName
                + ", apiKey=[redacted], apiSecret=[redacted]"
                + ", uploadDeleteTimeoutMs=" + uploadDeleteTimeoutMs
                + ", findConnectionRequestTimeoutMs=" + connectionRequestTimeoutMs
                + ", connectTimeoutMs=" + connectTimeoutMs
                + ", readTimeoutMs=" + readTimeoutMs + "]";
    }
}
