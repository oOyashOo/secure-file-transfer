package com.yashsomani.secure_file_transfer.security;

import com.yashsomani.secure_file_transfer.service.SecurityLogService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Handles failed or cancelled Google OAuth2 sign-in redirects without exposing sensitive error details.
 */
@Component
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    private final SecurityLogService securityLogService;

    public OAuth2LoginFailureHandler(SecurityLogService securityLogService) {
        this.securityLogService = securityLogService;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException, ServletException {

        SecurityContextHolder.clearContext();
        securityLogService.logActivity(
                "google-oauth",
                "LOGIN_FAILED",
                "Google OAuth sign-in failed or was cancelled",
                "FAILED"
        );
        response.sendRedirect("/login.html?oauthError=oauth_failed");
    }
}
