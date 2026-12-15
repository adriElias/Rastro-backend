package cat.itacademy.rastro.Rastro_backend.post;

import cat.itacademy.rastro.Rastro_backend.image.client.CloudinaryImageClient;
import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.security.JwtTokenIssuer;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.Email;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.PasswordHash;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.User;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserId;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verifyNoInteractions;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "JWT_SECRET=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "JWT_ISSUER=rastro-backend",
        "JWT_ACCESS_TOKEN_TTL_SECONDS=900"
})
class LostReportMultipartHttpIntegrationTest {

    private static final UUID USER_ID = UUID.fromString("518e694e-1ce1-41e7-a3ac-cf7b4d38f34a");
    private static final byte[] SIGNING_KEY = Base64.getDecoder().decode(
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
    );

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("lost_report_http_test")
            .withUsername("rastro_integration")
            .withPassword("rastro_integration");

    @LocalServerPort private int port;
    @Autowired private DataSource dataSource;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private CloudinaryImageClient imageClient;

    @BeforeEach
    void insertUser() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM post");
            statement.executeUpdate("DELETE FROM location");
            statement.executeUpdate("DELETE FROM app_user");
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO app_user (id, name, last_name, email, password_hash)
                     VALUES (?, 'Test', 'User', ?, 'hash')
                     """)) {
            statement.setObject(1, USER_ID);
            statement.setString(2, USER_ID + "@example.com");
            statement.executeUpdate();
        }
    }

    @Test
    void shouldReturnJson413ForFileAboveMultipartLimitOverRealHttp() throws Exception {
        byte[] oversizedImage = new byte[5 * 1024 * 1024 + 1];
        String boundary = "rastro-test-boundary";
        ByteArrayOutputStream multipartBody = new ByteArrayOutputStream();
        multipartBody.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"report\"\r\n"
                + "Content-Type: application/json\r\n\r\n{}\r\n--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"photo\"; filename=\"oversized.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        multipartBody.write(oversizedImage);
        multipartBody.write(("\r\n--" + boundary + "--\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        HttpResponseData response = postMultipartOverSocket(
                boundary, multipartBody.toByteArray(), tokenFor(USER_ID)
        );

        assertEquals(413, response.statusCode(), response.body());
        assertEquals("application/json", response.contentType());
        JsonNode error = objectMapper.readTree(response.body());
        assertEquals("IMAGE_TOO_LARGE", error.path("code").asString());
        assertEquals("The uploaded image exceeds 5 MiB", error.path("message").asString());
        assertEquals(0, error.path("fieldErrors").size());
        verifyNoInteractions(imageClient);
    }

    private String tokenFor(UUID userId) {
        JwtTokenIssuer issuer = new JwtTokenIssuer(
                SIGNING_KEY, "rastro-backend", Duration.ofMinutes(15), Clock.systemUTC()
        );
        return issuer.issueAccessToken(new User(
                new UserId(userId), "Test", "User", new Email(userId + "@example.com"),
                new PasswordHash("stored-hash"), null, Instant.now(), UserRole.USER, AccountStatus.ACTIVE
        ));
    }

    private HttpResponseData postMultipartOverSocket(String boundary, byte[] body, String token) throws Exception {
        try (Socket socket = new Socket("localhost", port)) {
            socket.setSoTimeout(10_000);
            OutputStream output = socket.getOutputStream();
            String requestHeaders = "POST /api/v1/lost-reports HTTP/1.1\r\n"
                    + "Host: localhost:" + port + "\r\n"
                    + "Authorization: Bearer " + token + "\r\n"
                    + "Content-Type: multipart/form-data; boundary=" + boundary + "\r\n"
                    + "Content-Length: " + body.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            output.write(requestHeaders.getBytes(StandardCharsets.ISO_8859_1));
            output.flush();

            Thread bodyWriter = new Thread(() -> {
                try {
                for (int offset = 0; offset < body.length; offset += 16 * 1024) {
                    int count = Math.min(16 * 1024, body.length - offset);
                    output.write(body, offset, count);
                }
                output.flush();
                } catch (IOException serverRejectedOversizedRequestEarly) {
                    // Tomcat can stop reading the body immediately after detecting the file-size overflow.
                }
            });
            bodyWriter.start();

            ByteArrayOutputStream responseBytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            try {
                int count;
                while ((count = socket.getInputStream().read(buffer)) != -1) {
                    responseBytes.write(buffer, 0, count);
                }
            } catch (SocketException resetAfterErrorResponse) {
                if (responseBytes.size() == 0) {
                    throw resetAfterErrorResponse;
                }
            }
            bodyWriter.join(10_000);
            if (bodyWriter.isAlive()) {
                throw new IOException("Timed out while sending the oversized multipart body");
            }
            return parseResponse(responseBytes.toByteArray());
        }
    }

    private HttpResponseData parseResponse(byte[] responseBytes) throws IOException {
        int headerEnd = indexOf(responseBytes, new byte[]{'\r', '\n', '\r', '\n'}, 0);
        if (headerEnd < 0) {
            throw new IOException("HTTP response headers were incomplete");
        }
        String headerBlock = new String(responseBytes, 0, headerEnd, StandardCharsets.ISO_8859_1);
        String[] headerLines = headerBlock.split("\r\n");
        int status = Integer.parseInt(headerLines[0].split(" ")[1]);
        String contentType = "";
        boolean chunked = false;
        for (int index = 1; index < headerLines.length; index++) {
            String line = headerLines[index];
            if (line.regionMatches(true, 0, "Content-Type:", 0, "Content-Type:".length())) {
                contentType = line.substring("Content-Type:".length()).trim().split(";", 2)[0];
            } else if (line.regionMatches(true, 0, "Transfer-Encoding:", 0, "Transfer-Encoding:".length())) {
                chunked = line.toLowerCase(java.util.Locale.ROOT).contains("chunked");
            }
        }

        int bodyStart = headerEnd + 4;
        byte[] responseBody = chunked
                ? decodeChunkedBody(responseBytes, bodyStart)
                : java.util.Arrays.copyOfRange(responseBytes, bodyStart, responseBytes.length);
        return new HttpResponseData(status, contentType,
                new String(responseBody, StandardCharsets.UTF_8));
    }

    private byte[] decodeChunkedBody(byte[] response, int offset) throws IOException {
        ByteArrayOutputStream decoded = new ByteArrayOutputStream();
        while (true) {
            int lineEnd = indexOf(response, new byte[]{'\r', '\n'}, offset);
            if (lineEnd < 0) {
                throw new IOException("HTTP chunk size was incomplete");
            }
            String sizeLine = new String(response, offset, lineEnd - offset, StandardCharsets.US_ASCII);
            int extension = sizeLine.indexOf(';');
            String sizeValue = extension < 0 ? sizeLine : sizeLine.substring(0, extension);
            int chunkSize = Integer.parseInt(sizeValue.trim(), 16);
            offset = lineEnd + 2;
            if (chunkSize == 0) {
                return decoded.toByteArray();
            }
            if (offset + chunkSize + 2 > response.length) {
                throw new IOException("HTTP response chunk was incomplete");
            }
            decoded.write(response, offset, chunkSize);
            offset += chunkSize + 2;
        }
    }

    private int indexOf(byte[] source, byte[] target, int start) {
        for (int index = start; index <= source.length - target.length; index++) {
            boolean matches = true;
            for (int targetIndex = 0; targetIndex < target.length; targetIndex++) {
                if (source[index + targetIndex] != target[targetIndex]) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return index;
            }
        }
        return -1;
    }

    private record HttpResponseData(int statusCode, String contentType, String body) {
    }

}
