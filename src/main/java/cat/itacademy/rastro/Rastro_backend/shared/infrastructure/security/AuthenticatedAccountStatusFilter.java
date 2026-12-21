package cat.itacademy.rastro.Rastro_backend.shared.infrastructure.security;

import cat.itacademy.rastro.Rastro_backend.shared.infrastructure.web.ApiErrorResponse;
import cat.itacademy.rastro.Rastro_backend.user.application.UserAccountStatusLookupPort;
import cat.itacademy.rastro.Rastro_backend.user.domain.model.AccountStatus;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class AuthenticatedAccountStatusFilter extends OncePerRequestFilter {

    private final UserAccountStatusLookupPort accountStatusLookup;
    private final ObjectMapper objectMapper;

    public AuthenticatedAccountStatusFilter(
            UserAccountStatusLookupPort accountStatusLookup,
            ObjectMapper objectMapper
    ) {
        this.accountStatusLookup = accountStatusLookup;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            filterChain.doFilter(request, response);
            return;
        }

        Optional<AccountStatus> accountStatus;
        try {
            accountStatus = accountStatusLookup.findAccountStatus(
                    UUID.fromString(jwtAuthentication.getToken().getSubject())
            );
        } catch (RuntimeException exception) {
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "ACCOUNT_STATUS_UNAVAILABLE", "Authentication temporarily unavailable");
            return;
        }

        if (accountStatus.filter(AccountStatus.ACTIVE::equals).isEmpty()) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "AUTHENTICATION_FAILED", "Authentication failed");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(code, message, List.of()));
    }
}
