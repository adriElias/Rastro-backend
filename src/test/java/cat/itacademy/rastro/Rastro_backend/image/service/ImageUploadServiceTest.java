package cat.itacademy.rastro.Rastro_backend.image.service;

import cat.itacademy.rastro.Rastro_backend.image.client.CloudinaryImageClient;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageStorageUnavailableException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageUploadRequestRejectedException;
import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageDimensions;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageSize;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImageUploadServiceTest {

    private static final UUID REPORT_ID = UUID.fromString("1fa2f30c-53fa-4a6f-911c-94d0396aa9a2");
    private static final ImagePublicId PUBLIC_ID = ImagePublicId.forLostReport(REPORT_ID);
    private static final String SECURE_URL = "https://res.cloudinary.com/demo/image/upload/"
            + PUBLIC_ID.value() + ".png";

    @Mock private ImageValidator validator;
    @Mock private CloudinaryImageClient client;

    private ImageUploadService service;

    @BeforeEach
    void setUp() {
        service = new ImageUploadService(validator, client);
        lenient().when(validator.validate(eq("pet.png"), eq("image/png"), any())).thenReturn(image());
    }

    @Test
    void shouldValidateAndResolveTimedOutUploadWhenCloudinaryConfirmsTheResource() {
        when(client.upload(eq(PUBLIC_ID), eq(ImageFormat.PNG), any()))
                .thenThrow(new IllegalStateException("timeout"));
        when(client.find(PUBLIC_ID)).thenReturn(Optional.of(new StoredImage(PUBLIC_ID, SECURE_URL)));

        StoredImage stored = service.upload(REPORT_ID, "pet.png", "image/png", new byte[]{1, 2, 3});

        assertEquals(PUBLIC_ID, stored.publicId());
        verify(validator).validate("pet.png", "image/png", new byte[]{1, 2, 3});
        verify(client, never()).delete(any());
    }

    @Test
    void shouldNotDeleteWhenUploadOutcomeCannotBeDetermined() {
        IllegalStateException uploadFailure = new IllegalStateException("timeout");
        IllegalStateException lookupFailure = new IllegalStateException("lookup unavailable");
        when(client.upload(eq(PUBLIC_ID), eq(ImageFormat.PNG), any()))
                .thenThrow(uploadFailure);
        when(client.find(PUBLIC_ID)).thenThrow(lookupFailure);

        ImageStorageUnavailableException failure = assertThrows(ImageStorageUnavailableException.class,
                () -> service.upload(REPORT_ID, "pet.png", "image/png", new byte[]{1, 2, 3}));

        assertSame(uploadFailure, failure.getCause());
        assertEquals(1, uploadFailure.getSuppressed().length);
        assertSame(lookupFailure, uploadFailure.getSuppressed()[0]);
        verify(client, never()).delete(any());
    }

    @Test
    void shouldDeleteAfterCloudinaryConfirmsUncertainUploadWasNotCreated() {
        when(client.upload(eq(PUBLIC_ID), eq(ImageFormat.PNG), any()))
                .thenThrow(new IllegalStateException("timeout"));
        when(client.find(PUBLIC_ID)).thenReturn(Optional.empty());

        assertThrows(ImageStorageUnavailableException.class,
                () -> service.upload(REPORT_ID, "pet.png", "image/png", new byte[]{1, 2, 3}));

        verify(client).delete(PUBLIC_ID);
    }

    @Test
    void shouldNotRunRemoteRecoveryForAConfirmedLocalRequestRejection() {
        when(client.upload(eq(PUBLIC_ID), eq(ImageFormat.PNG), any()))
                .thenThrow(new ImageUploadRequestRejectedException(new IllegalArgumentException("invalid request")));

        assertThrows(ImageStorageUnavailableException.class,
                () -> service.upload(REPORT_ID, "pet.png", "image/png", new byte[]{1, 2, 3}));

        verify(client, never()).find(any());
        verify(client, never()).delete(any());
    }

    @Test
    void shouldRetryCleanupWhenTheUncertainUploadAppearsAfterInitialDelete() {
        StoredImage lateUpload = new StoredImage(PUBLIC_ID, SECURE_URL);
        when(client.upload(eq(PUBLIC_ID), eq(ImageFormat.PNG), any()))
                .thenThrow(new IllegalStateException("timeout"));
        when(client.find(PUBLIC_ID)).thenReturn(
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(lateUpload), Optional.empty()
        );

        assertThrows(ImageStorageUnavailableException.class,
                () -> service.upload(REPORT_ID, "pet.png", "image/png", new byte[]{1, 2, 3}));

        verify(client, times(2)).delete(PUBLIC_ID);
    }

    @Test
    void shouldPreserveOriginalFailureWhenCompensationFails() {
        RuntimeException original = new RuntimeException("database failure");
        RuntimeException cleanup = new RuntimeException("cleanup failure");
        doThrow(cleanup).when(client).delete(PUBLIC_ID);

        service.delete(PUBLIC_ID, original);

        assertEquals(1, original.getSuppressed().length);
        assertSame(cleanup, original.getSuppressed()[0]);
    }

    @Test
    void shouldRejectUnexpectedUploadResponseAndAttemptCompensation() {
        when(client.upload(eq(PUBLIC_ID), eq(ImageFormat.PNG), any())).thenReturn(
                new StoredImage(new ImagePublicId("rastro/lost-reports/another"),
                        "https://res.cloudinary.com/demo/image/upload/wrong.png")
        );

        assertThrows(ImageStorageUnavailableException.class,
                () -> service.upload(REPORT_ID, "pet.png", "image/png", new byte[]{1, 2, 3}));

        verify(client).delete(PUBLIC_ID);
    }

    private ValidatedImage image() {
        return new ValidatedImage(ImageFormat.PNG, new ImageSize(3), new ImageDimensions(1, 1),
                new byte[]{1, 2, 3});
    }
}
