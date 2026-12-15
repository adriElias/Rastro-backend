package cat.itacademy.rastro.Rastro_backend.image.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudinaryPropertiesTest {

    @Test
    void shouldNotExposeCredentialsInGeneratedTextRepresentation() {
        CloudinaryProperties properties = new CloudinaryProperties(
                "test-cloud", "test-api-key-secret", "test-api-secret", 10000, 2000, 3000, 10000
        );

        String text = properties.toString();

        assertTrue(text.contains("test-cloud"));
        assertFalse(text.contains("test-api-key-secret"));
        assertFalse(text.contains("test-api-secret"));
    }

    @Test
    void shouldConvertTheApprovedMillisecondValuesToSdkSeconds() {
        CloudinaryProperties properties = new CloudinaryProperties(
                "test-cloud", "test-key", "test-secret", 10000, 2000, 3000, 10000
        );

        assertEquals(10, properties.uploadDeleteTimeoutSeconds());
        assertEquals(2, properties.connectionRequestTimeoutSeconds());
        assertEquals(3, properties.connectTimeoutSeconds());
        assertEquals(10, properties.readTimeoutSeconds());
    }

    @Test
    void shouldRejectMissingCredentialsAndNonPositiveTimeouts() {
        assertThrows(IllegalArgumentException.class,
                () -> new CloudinaryProperties(" ", "test-key", "test-secret", 10000, 2000, 3000, 10000));
        assertThrows(IllegalArgumentException.class,
                () -> new CloudinaryProperties("test-cloud", "test-key", "test-secret", 0, 2000, 3000, 10000));
        assertThrows(IllegalArgumentException.class,
                () -> new CloudinaryProperties("test-cloud", "test-key", "test-secret", 10000, 0, 3000, 10000));
        assertThrows(IllegalArgumentException.class,
                () -> new CloudinaryProperties("test-cloud", "test-key", "test-secret", 10000, 2000, -1, 10000));
        assertThrows(IllegalArgumentException.class,
                () -> new CloudinaryProperties("test-cloud", "test-key", "test-secret", 10000, 2000, 3000, 0));
    }
}
