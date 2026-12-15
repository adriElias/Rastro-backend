package cat.itacademy.rastro.Rastro_backend.image.client;

import com.cloudinary.Cloudinary;
import com.cloudinary.Api;
import com.cloudinary.api.ApiResponse;
import com.cloudinary.Uploader;
import com.cloudinary.api.AuthorizationRequired;
import com.cloudinary.api.exceptions.GeneralError;
import com.cloudinary.api.exceptions.NotFound;
import cat.itacademy.rastro.Rastro_backend.image.config.CloudinaryProperties;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageUploadOutcomeUnknownException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageStorageUnavailableException;
import cat.itacademy.rastro.Rastro_backend.image.exception.ImageUploadRequestRejectedException;
import cat.itacademy.rastro.Rastro_backend.image.exception.InvalidCloudinaryResponseException;
import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CloudinaryImageClientTest {

    private static final UUID REPORT_ID = UUID.fromString("97acb624-6dc7-4e3d-8088-e8172c933a58");
    private static final ImagePublicId PUBLIC_ID = ImagePublicId.forLostReport(REPORT_ID);

    @Mock private Cloudinary cloudinary;
    @Mock private Api api;
    @Mock private ApiResponse apiResponse;
    @Mock private Uploader uploader;

    @Test
    void shouldUploadUsingStablePublicIdAndValidateProviderResponse() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), any())).thenReturn(Map.of(
                "public_id", PUBLIC_ID.value(),
                "resource_type", "image",
                "secure_url", "https://res.cloudinary.com/demo/image/upload/" + PUBLIC_ID.value() + ".png"
        ));

        StoredImage stored = new CloudinaryImageClient(cloudinary, properties()).upload(
                PUBLIC_ID, ImageFormat.PNG, new byte[]{1}
        );

        assertEquals(PUBLIC_ID, stored.publicId());
        ArgumentCaptor<Map<String, Object>> options = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(), options.capture());
        assertEquals(PUBLIC_ID.value(), options.getValue().get("public_id"));
        assertEquals("image", options.getValue().get("resource_type"));
        assertEquals(false, options.getValue().get("overwrite"));
        assertEquals(false, options.getValue().get("unique_filename"));
        assertEquals("png", options.getValue().get("format"));
    }

    @Test
    void shouldNotPassIneffectivePerRequestTimeoutOptionsToUpload() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), any())).thenReturn(Map.of(
                "public_id", PUBLIC_ID.value(),
                "resource_type", "image",
                "secure_url", "https://res.cloudinary.com/demo/image/upload/" + PUBLIC_ID.value() + ".png"
        ));

        new CloudinaryImageClient(cloudinary, properties()).upload(PUBLIC_ID, ImageFormat.PNG, new byte[]{1});

        ArgumentCaptor<Map<String, Object>> options = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(), options.capture());
        assertNoTimeoutOptions(options.getValue());
    }

    @Test
    void shouldPassFindTimeoutOverridesAndOmitIneffectiveDeleteTimeoutOptions() throws Exception {
        when(cloudinary.api()).thenReturn(api);
        when(cloudinary.uploader()).thenReturn(uploader);
        when(api.resource(eq(PUBLIC_ID.value()), anyMap())).thenReturn(apiResponse);
        when(apiResponse.get("public_id")).thenReturn(PUBLIC_ID.value());
        when(apiResponse.get("resource_type")).thenReturn("image");
        when(apiResponse.get("secure_url")).thenReturn(
                "https://res.cloudinary.com/demo/image/upload/" + PUBLIC_ID.value() + ".png"
        );
        when(uploader.destroy(eq(PUBLIC_ID.value()), anyMap())).thenReturn(Map.of("result", "ok"));

        CloudinaryImageClient client = new CloudinaryImageClient(cloudinary, properties());
        client.find(PUBLIC_ID);
        client.delete(PUBLIC_ID);

        ArgumentCaptor<Map<String, Object>> findOptions = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<Map<String, Object>> deleteOptions = ArgumentCaptor.forClass(Map.class);
        verify(api).resource(eq(PUBLIC_ID.value()), findOptions.capture());
        verify(uploader).destroy(eq(PUBLIC_ID.value()), deleteOptions.capture());
        assertTimeoutOptions(findOptions.getValue());
        assertNoTimeoutOptions(deleteOptions.getValue());
    }

    @Test
    void shouldRejectUnexpectedProviderResponseWithoutExposingIt() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), any())).thenReturn(Map.of(
                "public_id", "another/resource",
                "resource_type", "image",
                "secure_url", "https://res.cloudinary.com/demo/image/upload/wrong.png"
        ));

        assertThrows(InvalidCloudinaryResponseException.class,
                () -> new CloudinaryImageClient(cloudinary, properties())
                        .upload(PUBLIC_ID, ImageFormat.PNG, new byte[]{1}));
    }

    @Test
    void shouldRejectSecureUrlsOutsideTheConfiguredCloudinaryDeliveryOrigin() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        List<Map<String, String>> responses = List.of(
                response("https://attacker.example/demo/image/upload/" + PUBLIC_ID.value() + ".png", "image"),
                response("https://res.cloudinary.com/other/image/upload/" + PUBLIC_ID.value() + ".png", "image"),
                response("http://res.cloudinary.com/demo/image/upload/" + PUBLIC_ID.value() + ".png", "image"),
                response("https://res.cloudinary.com:8443/demo/image/upload/" + PUBLIC_ID.value() + ".png", "image"),
                response("https://user@res.cloudinary.com/demo/image/upload/" + PUBLIC_ID.value() + ".png", "image"),
                response("not a url", "image"),
                response("https://res.cloudinary.com/demo/image/upload/" + PUBLIC_ID.value() + ".png", "video")
        );
        Iterator<Map<String, String>> responsesIterator = responses.iterator();
        when(uploader.upload(any(), any())).thenAnswer(invocation -> responsesIterator.next());

        CloudinaryImageClient client = new CloudinaryImageClient(cloudinary, properties());
        for (int i = 0; i < responses.size(); i++) {
            assertThrows(InvalidCloudinaryResponseException.class,
                    () -> client.upload(PUBLIC_ID, ImageFormat.PNG, new byte[]{1}));
        }
    }

    @Test
    void shouldMarkProviderUploadFailureAsOutcomeUnknown() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), any())).thenThrow(new IOException("transport timeout"));

        assertThrows(ImageUploadOutcomeUnknownException.class,
                () -> new CloudinaryImageClient(cloudinary, properties())
                        .upload(PUBLIC_ID, ImageFormat.PNG, new byte[]{1}));
    }

    @Test
    void shouldClassifySdkIllegalArgumentFailureAsLocallyRejectedRequest() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(), any())).thenThrow(new IllegalArgumentException("local request error"));

        assertThrows(ImageUploadRequestRejectedException.class,
                () -> new CloudinaryImageClient(cloudinary, properties())
                        .upload(PUBLIC_ID, ImageFormat.PNG, new byte[]{1}));
    }

    @Test
    void shouldTreatTypedNotFoundAsConfirmedAbsenceEvenWithout404InMessage() throws Exception {
        when(cloudinary.api()).thenReturn(api);
        when(api.resource(eq(PUBLIC_ID.value()), anyMap())).thenThrow(new NotFound("Resource does not exist"));

        assertEquals(java.util.Optional.empty(), new CloudinaryImageClient(cloudinary, properties()).find(PUBLIC_ID));
    }

    @Test
    void shouldPropagateAuthenticationFailureFromResourceLookup() throws Exception {
        assertFindFailure(new AuthorizationRequired("Authentication rejected"));
    }

    @Test
    void shouldPropagateCommunicationFailureFromResourceLookup() throws Exception {
        assertFindFailure(new IOException("Connection failed"));
    }

    @Test
    void shouldPropagateTimeoutFromResourceLookup() throws Exception {
        assertFindFailure(new SocketTimeoutException("Response timed out"));
    }

    @Test
    void shouldNotTreatAnUnrelated404MessageAsConfirmedAbsence() throws Exception {
        assertFindFailure(new GeneralError("Unexpected gateway text mentions 404"));
    }

    private void assertFindFailure(Exception failure) throws Exception {
        when(cloudinary.api()).thenReturn(api);
        when(api.resource(eq(PUBLIC_ID.value()), anyMap())).thenThrow(failure);

        ImageStorageUnavailableException thrown = assertThrows(ImageStorageUnavailableException.class,
                () -> new CloudinaryImageClient(cloudinary, properties()).find(PUBLIC_ID));

        assertEquals(failure, thrown.getCause());
    }

    private CloudinaryProperties properties() {
        return new CloudinaryProperties("demo", "test-key", "test-secret", 10000, 2000, 3000, 10000);
    }

    private Map<String, String> response(String secureUrl, String resourceType) {
        return Map.of(
                "public_id", PUBLIC_ID.value(),
                "resource_type", resourceType,
                "secure_url", secureUrl
        );
    }

    private void assertTimeoutOptions(Map<String, Object> options) {
        assertEquals(10, options.get("timeout"));
        assertEquals(2, options.get("connection_request_timeout"));
        assertEquals(3, options.get("connect_timeout"));
    }

    private void assertNoTimeoutOptions(Map<String, Object> options) {
        assertFalse(options.containsKey("timeout"));
        assertFalse(options.containsKey("connection_request_timeout"));
        assertFalse(options.containsKey("connect_timeout"));
    }
}
