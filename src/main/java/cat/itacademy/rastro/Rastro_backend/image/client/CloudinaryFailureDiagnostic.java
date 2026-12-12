package cat.itacademy.rastro.Rastro_backend.image.client;

import com.cloudinary.api.AuthorizationRequired;
import com.cloudinary.api.exceptions.NotFound;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeoutException;

/** Safe, message-free summary of an SDK failure for operational logs. */
public record CloudinaryFailureDiagnostic(String exceptionType, String causeTypes, String category) {

    public static CloudinaryFailureDiagnostic from(Throwable failure) {
        Throwable root = failure == null ? new IllegalStateException("Unknown failure") : failure;
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Throwable> pending = new ArrayDeque<>();
        LinkedHashSet<String> causeTypes = new LinkedHashSet<>();
        pending.add(root);
        String category = "unknown";

        while (!pending.isEmpty() && visited.size() < 16) {
            Throwable current = pending.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            if (current != root) {
                causeTypes.add(current.getClass().getSimpleName());
            }
            if (current instanceof AuthorizationRequired) {
                category = "authentication";
            } else if (current instanceof IllegalArgumentException) {
                category = "local_request_rejected";
            } else if (current instanceof NotFound) {
                category = "not_found";
            } else if (current instanceof SocketTimeoutException
                    || current instanceof HttpTimeoutException
                    || current instanceof TimeoutException) {
                category = "timeout";
            } else if (current instanceof ConnectException) {
                category = "connectivity";
            } else if ("unknown".equals(category) && current instanceof IOException) {
                category = "io_failure_outcome_unconfirmed";
            }
            if (current.getCause() != null) {
                pending.addLast(current.getCause());
            }
            for (Throwable suppressed : current.getSuppressed()) {
                pending.addLast(suppressed);
            }
        }

        return new CloudinaryFailureDiagnostic(root.getClass().getSimpleName(),
                String.join(",", causeTypes), category);
    }
}
