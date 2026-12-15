package cat.itacademy.rastro.Rastro_backend.image.client;

import cat.itacademy.rastro.Rastro_backend.image.config.CloudinaryProperties;
import cat.itacademy.rastro.Rastro_backend.image.model.StoredImage;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImageFormat;
import cat.itacademy.rastro.Rastro_backend.image.model.valueobject.ImagePublicId;
import com.cloudinary.Api;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.sun.net.httpserver.HttpServer;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.config.Configurable;
import org.apache.hc.client5.http.config.RequestConfig;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudinaryHttp5IntegrationTest {

    private static final String CLOUD_NAME = "test-cloud";
    @Test
    void shouldUploadMultipartUsingRealCloudinaryHttp5Strategy() throws Exception {
        byte[] imageBytes = jpegBytes();
        AtomicReference<byte[]> receivedBody = new AtomicReference<>();
        AtomicReference<byte[]> deleteBody = new AtomicReference<>();
        AtomicReference<String> requestContentType = new AtomicReference<>();
        AtomicReference<String> requestPath = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1_1/" + CLOUD_NAME + "/image/", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            byte[] response;
            if (exchange.getRequestURI().getPath().endsWith("/upload")) {
                requestContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
                receivedBody.set(readAll(exchange.getRequestBody()));
                ImagePublicId publicId = ImagePublicId.forLostReport(REPORT_ID);
                response = ("{\"public_id\":\"" + publicId.value()
                        + "\",\"resource_type\":\"image\",\"secure_url\":\"https://res.cloudinary.com/"
                        + CLOUD_NAME + "/image/upload/" + publicId.value() + ".jpg\"}")
                        .getBytes(StandardCharsets.UTF_8);
            } else {
                deleteBody.set(readAll(exchange.getRequestBody()));
                response = "{\"result\":\"ok\"}".getBytes(StandardCharsets.UTF_8);
            }
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();

        try {
            ImagePublicId publicId = ImagePublicId.forLostReport(REPORT_ID);
            String uploadPrefix = "http://127.0.0.1:" + server.getAddress().getPort();
            CloudinaryProperties properties = properties();
            Cloudinary cloudinary = new Cloudinary(ObjectUtils.asMap(
                    "cloud_name", CLOUD_NAME,
                    "api_key", "local-test-key",
                    "api_secret", "local-test-secret",
                    "upload_prefix", uploadPrefix,
                    "timeout", properties.uploadDeleteTimeoutSeconds()
            ));
            CloudinaryImageClient client = new CloudinaryImageClient(cloudinary, properties);

            StoredImage stored = client.upload(publicId, ImageFormat.JPEG, imageBytes);

            assertEquals(publicId, stored.publicId());
            assertEquals("/v1_1/" + CLOUD_NAME + "/image/upload", requestPath.get());
            assertTrue(requestContentType.get().startsWith("multipart/form-data"),
                    () -> "Unexpected content type: " + requestContentType.get());
            byte[] body = receivedBody.get();
            assertTrue(contains(body, imageBytes), "The raw image bytes must be present in the multipart body");
            String bodyText = new String(body, StandardCharsets.ISO_8859_1);
            assertTrue(bodyText.contains("name=\"public_id\"\r\n\r\n" + publicId.value()));
            assertTrue(bodyText.contains("name=\"overwrite\"\r\n\r\nfalse"));
            assertTrue(bodyText.contains("name=\"unique_filename\"\r\n\r\nfalse"));
            assertTrue(bodyText.contains("name=\"format\"\r\n\r\njpg"));
            assertTrue(bodyText.contains("name=\"api_key\"\r\n\r\nlocal-test-key"));
            assertTrue(bodyText.matches("(?s).*name=\"signature\"\\r\\n\\r\\n[0-9a-f]+.*"));
            assertTrue(bodyText.contains("name=\"timestamp\"\r\n\r\n"));
            assertTrue(bodyText.contains("name=\"type\"\r\n\r\nupload"));
            assertStrategyTimeouts(cloudinary, "uploaderStrategy", 10000, 10000, 10000);

            client.delete(publicId);

            assertTrue(requestPath.get().endsWith("/destroy"));
            assertTrue(new String(deleteBody.get(), StandardCharsets.ISO_8859_1)
                    .contains("name=\"invalidate\"\r\n\r\ntrue"));
            assertStrategyTimeouts(cloudinary, "uploaderStrategy", 10000, 10000, 10000);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldPreserveIndependentFindTimeoutsThroughTheRealApiStrategy() throws Exception {
        AtomicReference<String> requestPath = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1_1/" + CLOUD_NAME + "/resources/image/upload/", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            ImagePublicId publicId = ImagePublicId.forLostReport(REPORT_ID);
            byte[] response = ("{\"public_id\":\"" + publicId.value()
                    + "\",\"resource_type\":\"image\",\"secure_url\":\"https://res.cloudinary.com/"
                    + CLOUD_NAME + "/image/upload/" + publicId.value() + ".jpg\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();

        try {
            String uploadPrefix = "http://127.0.0.1:" + server.getAddress().getPort();
            CloudinaryProperties properties = properties();
            Cloudinary cloudinary = new Cloudinary(ObjectUtils.asMap(
                    "cloud_name", CLOUD_NAME,
                    "api_key", "local-test-key",
                    "api_secret", "local-test-secret",
                    "upload_prefix", uploadPrefix,
                    "timeout", properties.uploadDeleteTimeoutSeconds()
            ));
            ImagePublicId publicId = ImagePublicId.forLostReport(REPORT_ID);

            StoredImage stored = new CloudinaryImageClient(cloudinary, properties).find(publicId).orElseThrow();

            assertEquals(publicId, stored.publicId());
            assertEquals("/v1_1/" + CLOUD_NAME + "/resources/image/upload/" + publicId.value(), requestPath.get());
            assertTrue(authorization.get().startsWith("Basic "));
            assertStrategyTimeouts(cloudinary, "apiStrategy", 10000, 10000, 10000);

            RequestConfig effectiveFindRequest = buildRealFindRequestConfig(cloudinary, properties, publicId,
                    uploadPrefix);
            assertRequestTimeouts(effectiveFindRequest, 10000, 2000, 3000);
        } finally {
            server.stop(0);
        }
    }

    private static final UUID REPORT_ID = UUID.fromString("b0125ab5-b2fd-4ea9-a412-3b4e4662f0c9");

    private CloudinaryProperties properties() {
        return new CloudinaryProperties(CLOUD_NAME, "local-test-key", "local-test-secret",
                10000, 2000, 3000, 10000);
    }

    private RequestConfig buildRealFindRequestConfig(
            Cloudinary cloudinary,
            CloudinaryProperties properties,
            ImagePublicId publicId,
            String uploadPrefix
    ) throws Exception {
        Object apiStrategy = fieldValue(cloudinary, "apiStrategy");
        Method prepareRequest = apiStrategy.getClass().getDeclaredMethod("prepareRequest",
                Api.HttpMethod.class, String.class, Map.class, Map.class);
        prepareRequest.setAccessible(true);
        String apiUrl = uploadPrefix + "/v1_1/" + CLOUD_NAME + "/resources/image/upload/" + publicId.value();
        Map<String, Object> options = ObjectUtils.asMap(
                "resource_type", "image",
                "type", "upload",
                "timeout", properties.readTimeoutSeconds(),
                "connection_request_timeout", properties.connectionRequestTimeoutSeconds(),
                "connect_timeout", properties.connectTimeoutSeconds()
        );
        HttpUriRequestBase request = (HttpUriRequestBase) prepareRequest.invoke(apiStrategy,
                Api.HttpMethod.GET, apiUrl, Map.of(), options);
        assertNotNull(request.getConfig());
        return request.getConfig();
    }

    private void assertStrategyTimeouts(
            Cloudinary cloudinary,
            String strategyFieldName,
            long responseMs,
            long connectionRequestMs,
            long connectMs
    ) throws Exception {
        Object strategy = fieldValue(cloudinary, strategyFieldName);
        Object httpClient = fieldValue(strategy, "client");
        RequestConfig effectiveConfig = ((Configurable) httpClient).getConfig();
        assertRequestTimeouts(effectiveConfig, responseMs, connectionRequestMs, connectMs);
    }

    private Object fieldValue(Object instance, String name) throws Exception {
        Field field = instance.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(instance);
    }

    private void assertRequestTimeouts(RequestConfig config, long responseMs, long connectionRequestMs, long connectMs) {
        assertNotNull(config.getResponseTimeout());
        assertNotNull(config.getConnectionRequestTimeout());
        assertNotNull(config.getConnectTimeout());
        assertEquals(responseMs, config.getResponseTimeout().toMilliseconds());
        assertEquals(connectionRequestMs, config.getConnectionRequestTimeout().toMilliseconds());
        assertEquals(connectMs, config.getConnectTimeout().toMilliseconds());
    }

    private byte[] jpegBytes() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", output);
        return output.toByteArray();
    }

    private static byte[] readAll(java.io.InputStream input) throws java.io.IOException {
        try (input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            input.transferTo(output);
            return output.toByteArray();
        }
    }

    private boolean contains(byte[] source, byte[] target) {
        for (int offset = 0; offset <= source.length - target.length; offset++) {
            boolean match = true;
            for (int index = 0; index < target.length; index++) {
                if (source[offset + index] != target[index]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
    }
}
