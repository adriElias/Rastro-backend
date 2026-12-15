package cat.itacademy.rastro.Rastro_backend.image.client;

import com.cloudinary.Cloudinary;
import com.cloudinary.api.AuthorizationRequired;
import com.cloudinary.api.exceptions.NotFound;
import com.cloudinary.utils.ObjectUtils;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageStorageUnavailableException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageUploadOutcomeUnknownException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageUploadRequestRejectedException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidCloudinaryResponseException;
import cat.itacademy.rastro.Rastro_backend.image.config.CloudinaryProperties;
import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class CloudinaryImageClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(CloudinaryImageClient.class);

    private final Cloudinary cloudinary;
    private final CloudinaryProperties properties;

    public CloudinaryImageClient(Cloudinary cloudinary, CloudinaryProperties properties) {
        this.cloudinary = cloudinary;
        this.properties = properties;
    }

    public StoredImage upload(ImagePublicId publicId, ImageFormat format, byte[] imageBytes) {
        String expectedPublicId = publicId.value();
        try {
            Map<String, Object> options = new HashMap<>(ObjectUtils.asMap(
                        "resource_type", "image",
                        "public_id", expectedPublicId,
                        "overwrite", false,
                        "unique_filename", false,
                        "type", "upload",
                        "format", format.canonicalExtension()
                ));
            Map<?, ?> response = cloudinary.uploader().upload(imageBytes, options);
            String returnedPublicId = stringValue(response.get("public_id"));
            String resourceType = stringValue(response.get("resource_type"));
            String secureUrl = stringValue(response.get("secure_url"));
            if (!expectedPublicId.equals(returnedPublicId) || !"image".equals(resourceType)
                    || !isExpectedSecureUrl(secureUrl, publicId, format)) {
                throw new InvalidCloudinaryResponseException();
            }
            return new StoredImage(publicId, secureUrl);
        } catch (InvalidCloudinaryResponseException exception) {
            logFailure("upload", publicId, exception);
            throw exception;
        } catch (IllegalArgumentException exception) {
            logFailure("upload", publicId, exception);
            throw new ImageUploadRequestRejectedException(exception);
        } catch (Exception exception) {
            logFailure("upload", publicId, exception);
            throw new ImageUploadOutcomeUnknownException(exception);
        }
    }

    public void delete(ImagePublicId publicId) {
        try {
            Map<String, Object> options = new HashMap<>(ObjectUtils.asMap(
                    "resource_type", "image",
                    "type", "upload",
                    "invalidate", true
            ));
            Map<?, ?> response = cloudinary.uploader().destroy(publicId.value(), options);
            Object result = response.get("result");
            if (!"ok".equals(result) && !"not found".equals(result)) {
                ImageStorageUnavailableException failure = new ImageStorageUnavailableException();
                logFailure("delete", publicId, failure);
                throw failure;
            }
        } catch (ImageStorageUnavailableException exception) {
            throw exception;
        } catch (Exception exception) {
            logFailure("delete", publicId, exception);
            throw new ImageStorageUnavailableException(exception);
        }
    }

    public Optional<StoredImage> find(ImagePublicId publicId) {
        try {
            Map<String, Object> options = findTimeoutOptions();
            options.putAll(ObjectUtils.asMap("resource_type", "image", "type", "upload"));
            Map<?, ?> response = cloudinary.api().resource(publicId.value(), options);
            String returnedId = stringValue(response.get("public_id"));
            String resourceType = stringValue(response.get("resource_type"));
            String secureUrl = stringValue(response.get("secure_url"));
            if (!publicId.value().equals(returnedId) || !"image".equals(resourceType)
                    || !isExpectedSecureUrl(secureUrl, publicId, null)) {
                ImageStorageUnavailableException failure = new ImageStorageUnavailableException();
                logFailure("find", publicId, failure);
                throw failure;
            }
            return Optional.of(new StoredImage(publicId, secureUrl));
        } catch (NotFound exception) {
            return Optional.empty();
        } catch (ImageStorageUnavailableException exception) {
            throw exception;
        } catch (Exception exception) {
            logFailure("find", publicId, exception);
            throw new ImageStorageUnavailableException(exception);
        }
    }

    private void logFailure(String stage, ImagePublicId publicId, Throwable failure) {
        CloudinaryFailureDiagnostic diagnostic = CloudinaryFailureDiagnostic.from(failure);
        LOGGER.error("Cloudinary operation failed stage={} publicId={} exceptionType={} causeTypes={} category={}",
                stage, publicId.value(), diagnostic.exceptionType(), diagnostic.causeTypes(), diagnostic.category());
    }

    private String stringValue(Object value) {
        return value instanceof String string ? string : null;
    }

    private Map<String, Object> findTimeoutOptions() {
        return new HashMap<>(ObjectUtils.asMap(
                "timeout", properties.readTimeoutSeconds(),
                "connection_request_timeout", properties.connectionRequestTimeoutSeconds(),
                "connect_timeout", properties.connectTimeoutSeconds()
        ));
    }

    private boolean isExpectedSecureUrl(String value, ImagePublicId publicId, ImageFormat expectedFormat) {
        if (value == null) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            String path = uri.getPath();
            String expectedPathPrefix = "/" + properties.cloudName() + "/image/upload/";
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !"res.cloudinary.com".equalsIgnoreCase(uri.getHost())
                    || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)
                    || uri.getRawFragment() != null
                    || path == null || !path.startsWith(expectedPathPrefix)) {
                return false;
            }
            Matcher matcher = Pattern.compile(
                    ".*/" + Pattern.quote(publicId.value()) + "\\.([A-Za-z0-9]+)$"
            ).matcher(path);
            if (!matcher.matches()) {
                return false;
            }
            Optional<ImageFormat> urlFormat = ImageFormat.fromExtension(matcher.group(1));
            return urlFormat.isPresent() && (expectedFormat == null || urlFormat.get() == expectedFormat);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
