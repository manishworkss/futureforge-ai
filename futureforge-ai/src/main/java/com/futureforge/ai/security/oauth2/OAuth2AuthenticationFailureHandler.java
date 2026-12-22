package com.futureforge.ai.security.oauth2;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
@Slf4j
public class OAuth2AuthenticationFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    private final HttpCookieOAuth2AuthorizationRequestRepository httpCookieOAuth2AuthorizationRequestRepository;

    @Value("${app.oauth2.redirect-uri}")
    private String redirectUri;

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) throws IOException {
        log.warn("OAuth2 authentication failed: {}", exception != null ? exception.getMessage() : "unknown error", exception);
        String safeMessage = sanitizeErrorMessage(exception);
        String encoded = URLEncoder.encode(safeMessage, StandardCharsets.UTF_8).replace("+", "%20");
        String targetUrl = UriComponentsBuilder.fromUriString(redirectUri)
                .fragment("error=" + encoded)
                .build().toUriString();

        httpCookieOAuth2AuthorizationRequestRepository.removeAuthorizationRequestCookies(request, response);

        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }

    private String sanitizeErrorMessage(AuthenticationException exception) {
        if (exception == null || exception.getMessage() == null || exception.getMessage().isBlank()) {
            return "Google sign-in failed. Please try again.";
        }
        String raw = exception.getMessage().trim();
        if (raw.contains("not verified")) {
            return "Your local account email is not verified yet. Please sign in with your password or reset it.";
        }
        return "Google sign-in failed. Please try again.";
    }
}
