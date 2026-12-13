package com.yashsomani.secure_file_transfer.security;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.controller.LoginController;
import com.yashsomani.secure_file_transfer.service.AccountSecurityService;
import com.yashsomani.secure_file_transfer.service.GoogleOAuthService;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;
import com.yashsomani.secure_file_transfer.service.SessionManagementService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

/**
 * Completes Google OAuth2 sign-in using SecureVault's {@link UserPrincipal},
 * preserving lockout enforcement, optional TOTP 2FA challenges, session tracking,
 * and audit logging.
 */
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final GoogleOAuthService googleOAuthService;
    private final AccountSecurityService accountSecurityService;
    private final SessionManagementService sessionManagementService;
    private final SecurityLogService securityLogService;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public OAuth2LoginSuccessHandler(
            GoogleOAuthService googleOAuthService,
            AccountSecurityService accountSecurityService,
            SessionManagementService sessionManagementService,
            SecurityLogService securityLogService) {
        this.googleOAuthService = googleOAuthService;
        this.accountSecurityService = accountSecurityService;
        this.sessionManagementService = sessionManagementService;
        this.securityLogService = securityLogService;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {

        if (!(authentication.getPrincipal() instanceof OAuth2User oauthUser)) {
            abortToLogin(request, response, "oauth_failed");
            return;
        }

        String sub = oauthUser.getAttribute("sub");
        String email = oauthUser.getAttribute("email");
        Boolean emailVerifiedAttr = oauthUser.getAttribute("email_verified");
        boolean emailVerified = Boolean.TRUE.equals(emailVerifiedAttr);
        String name = oauthUser.getAttribute("name");

        User user;
        try {
            user = googleOAuthService.resolveOrProvisionGoogleUser(sub, email, emailVerified, name);
        } catch (IllegalStateException ex) {
            securityLogService.logActivity(
                    email != null ? email : "google-oauth",
                    "LOGIN_FAILED",
                    "Google Sign-In rejected: " + ex.getMessage(),
                    "FAILED"
            );
            abortToLogin(request, response, ex.getMessage());
            return;
        } catch (RuntimeException ex) {
            securityLogService.logActivity(
                    email != null ? email : "google-oauth",
                    "LOGIN_FAILED",
                    "Google Sign-In failed claim validation",
                    "FAILED"
            );
            abortToLogin(request, response, "oauth_failed");
            return;
        }

        if (accountSecurityService.isAccountLocked(user)) {
            securityLogService.logActivity(
                    user.getEmail(),
                    "LOGIN_BLOCKED_LOCKED",
                    "Google Sign-In rejected while account is temporarily locked",
                    "FAILED"
            );
            abortToLogin(request, response, "account_locked");
            return;
        }

        accountSecurityService.resetFailedLogins(user);
        HttpSession session = request.getSession(true);

        if (user.isTwoFactorEnabled()) {
            clearContext(request, response);
            session.setAttribute(LoginController.PENDING_2FA_EMAIL, user.getEmail());
            session.setAttribute(
                    LoginController.PENDING_2FA_EXPIRES_AT,
                    Instant.now().plusSeconds(LoginController.CHALLENGE_TTL_SECONDS)
            );
            session.setAttribute(LoginController.PENDING_2FA_ATTEMPTS, 0);
            response.sendRedirect("/login.html?oauth2fa=1");
            return;
        }

        session.removeAttribute(LoginController.PENDING_2FA_EMAIL);
        session.removeAttribute(LoginController.PENDING_2FA_EXPIRES_AT);
        session.removeAttribute(LoginController.PENDING_2FA_ATTEMPTS);

        UserPrincipal principal = new UserPrincipal(user);
        Authentication vaultAuth = UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities()
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(vaultAuth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        sessionManagementService.registerSession(user, request);
        securityLogService.logActivity(
                user.getEmail(),
                "LOGIN_SUCCESS",
                "Signed in with Google",
                "SUCCESS"
        );

        response.sendRedirect("/upload.html");
    }

    private void clearContext(HttpServletRequest request, HttpServletResponse response) {
        SecurityContext empty = SecurityContextHolder.createEmptyContext();
        SecurityContextHolder.clearContext();
        securityContextRepository.saveContext(empty, request, response);
    }

    private void abortToLogin(HttpServletRequest request, HttpServletResponse response, String errorCode)
            throws IOException {
        clearContext(request, response);
        response.sendRedirect("/login.html?oauthError=" + errorCode);
    }
}
