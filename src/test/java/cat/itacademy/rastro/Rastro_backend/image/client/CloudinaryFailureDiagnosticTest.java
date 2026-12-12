package cat.itacademy.rastro.Rastro_backend.image.client;

import com.cloudinary.api.AuthorizationRequired;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CloudinaryFailureDiagnosticTest {

    @Test
    void shouldDescribeFailureTypesWithoutIncludingMessagesOrSecrets() {
        IOException uploadFailure = new IOException("private upload details");
        uploadFailure.addSuppressed(new AuthorizationRequired("secret-signature-value"));

        CloudinaryFailureDiagnostic diagnostic = CloudinaryFailureDiagnostic.from(uploadFailure);

        assertEquals("IOException", diagnostic.exceptionType());
        assertEquals("AuthorizationRequired", diagnostic.causeTypes());
        assertEquals("authentication", diagnostic.category());
        assertFalse(diagnostic.toString().contains("private upload details"));
        assertFalse(diagnostic.toString().contains("secret-signature-value"));
    }

    @Test
    void shouldIdentifyTimeoutWithoutTreatingAllIoExceptionsAsCertainLocalFailures() {
        CloudinaryFailureDiagnostic timeout = CloudinaryFailureDiagnostic.from(
                new IOException("redacted", new SocketTimeoutException("redacted timeout")));
        CloudinaryFailureDiagnostic genericIo = CloudinaryFailureDiagnostic.from(new IOException("redacted"));

        assertEquals("timeout", timeout.category());
        assertEquals("io_failure_outcome_unconfirmed", genericIo.category());
    }
}
