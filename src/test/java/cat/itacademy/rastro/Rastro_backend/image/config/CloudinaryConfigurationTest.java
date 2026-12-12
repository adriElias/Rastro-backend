package cat.itacademy.rastro.Rastro_backend.image.config;

import com.cloudinary.Cloudinary;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CloudinaryConfigurationTest {

    @Test
    void shouldConfigureTheApprovedGlobalUploadAndDeleteTimeout() {
        CloudinaryProperties properties = new CloudinaryProperties(
                "test-cloud", "test-key", "test-secret", 10000, 2000, 3000, 10000
        );

        Cloudinary cloudinary = new CloudinaryConfiguration().cloudinary(properties);

        assertEquals(10, cloudinary.config.timeout);
    }
}
