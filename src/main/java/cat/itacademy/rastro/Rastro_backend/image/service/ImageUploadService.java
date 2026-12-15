package cat.itacademy.rastro.Rastro_backend.image.service;

import cat.itacademy.rastro.Rastro_backend.image.client.CloudinaryImageClient;
import cat.itacademy.rastro.Rastro_backend.image.client.CloudinaryFailureDiagnostic;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageStorageUnavailableException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidCloudinaryResponseException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageUploadRequestRejectedException;
import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.Optional;

@Service
public class ImageUploadService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageUploadService.class);
    private static final long[] LOOKUP_DELAYS_MILLIS = {0, 250, 750};
    private static final long[] POST_DELETE_LOOKUP_DELAYS_MILLIS = {250, 500};
    private final ImageValidator validator;
    private final CloudinaryImageClient client;

    public ImageUploadService(ImageValidator validator, CloudinaryImageClient client) {
        this.validator = validator;
        this.client = client;
    }

    public StoredImage upload(UUID reportId, String filename, String contentType, byte[] bytes) {
        ImagePublicId publicId = ImagePublicId.forLostReport(reportId);
        return uploadWithPublicId(publicId, filename, contentType, bytes);
    }

    public StoredImage uploadWithPublicId(ImagePublicId publicId, String filename, String contentType, byte[] bytes) {
        if (publicId == null) {
            throw new IllegalArgumentException("Image public identifier cannot be null");
        }
        ValidatedImage image = validator.validate(filename, contentType, bytes);
        try {
            StoredImage stored = client.upload(publicId, image.format(), image.bytes());
            if (stored == null || !publicId.equals(stored.publicId())
                    || stored.secureUrl() == null || !stored.secureUrl().startsWith("https://")) {
                throw new InvalidCloudinaryResponseException();
            }
            return stored;
        } catch (InvalidCloudinaryResponseException exception) {
            safeDelete(publicId);
            throw new ImageStorageUnavailableException(exception);
        } catch (ImageUploadRequestRejectedException exception) {
            throw new ImageStorageUnavailableException(exception);
        } catch (RuntimeException uploadFailure) {
            for (long delay : LOOKUP_DELAYS_MILLIS) {
                if (delay > 0) {
                    sleep(delay);
                }
                try {
                    Optional<StoredImage> stored = client.find(publicId);
                    if (stored.isPresent()) {
                        StoredImage result = stored.get();
                        if (publicId.equals(result.publicId()) && result.secureUrl() != null) {
                            return result;
                        }
                        throw new ImageStorageUnavailableException();
                    }
                } catch (RuntimeException lookupFailure) {
                    uploadFailure.addSuppressed(lookupFailure);
                    logFailure("upload_recovery", publicId, uploadFailure);
                    throw new ImageStorageUnavailableException(uploadFailure);
                }
            }
            cleanupAndCheckForLateUpload(publicId, uploadFailure);
            throw new ImageStorageUnavailableException(uploadFailure);
        }
    }

    public void delete(ImagePublicId publicId, Throwable originalFailure) {
        try {
            client.delete(publicId);
        } catch (RuntimeException cleanupFailure) {
            originalFailure.addSuppressed(cleanupFailure);
            logFailure("delete_compensation", publicId, cleanupFailure);
        }
    }

    /** Post-commit cleanup is best effort; a failed delete can leave an orphaned provider asset. */
    public void deleteObsolete(ImagePublicId publicId) {
        try {
            client.delete(publicId);
        } catch (RuntimeException cleanupFailure) {
            logFailure("obsolete_asset_cleanup", publicId, cleanupFailure);
        }
    }

    private void safeDelete(ImagePublicId publicId) {
        try {
            client.delete(publicId);
        } catch (RuntimeException cleanupFailure) {
            logFailure("delete_cleanup", publicId, cleanupFailure);
        }
    }

    private void cleanupAndCheckForLateUpload(ImagePublicId publicId, RuntimeException originalFailure) {
        try {
            client.delete(publicId);
        } catch (RuntimeException cleanupFailure) {
            originalFailure.addSuppressed(cleanupFailure);
            logFailure("delete_uncertain_upload", publicId, cleanupFailure);
            return;
        }

        for (long delay : POST_DELETE_LOOKUP_DELAYS_MILLIS) {
            try {
                sleep(delay);
                Optional<StoredImage> lateUpload = client.find(publicId);
                if (lateUpload.isPresent()) {
                    client.delete(publicId);
                }
            } catch (RuntimeException cleanupFailure) {
                originalFailure.addSuppressed(cleanupFailure);
                logFailure("find_uncertain_upload", publicId, cleanupFailure);
                return;
            }
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ImageStorageUnavailableException(exception);
        }
    }

    private void logFailure(String stage, ImagePublicId publicId, Throwable failure) {
        CloudinaryFailureDiagnostic diagnostic = CloudinaryFailureDiagnostic.from(failure);
        LOGGER.error("Cloudinary recovery failed stage={} publicId={} exceptionType={} causeTypes={} category={}",
                stage, publicId.value(), diagnostic.exceptionType(), diagnostic.causeTypes(), diagnostic.category());
    }

}
