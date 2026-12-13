package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.security.UserPrincipal;
import com.yashsomani.secure_file_transfer.service.AccountSecurityService;
import com.yashsomani.secure_file_transfer.service.LoginRateLimiterService;
import com.yashsomani.secure_file_transfer.service.SecretEncryptionService;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;
import com.yashsomani.secure_file_transfer.service.SessionManagementService;
import com.yashsomani.secure_file_transfer.service.TotpService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

    public static final String PENDING_2FA_EMAIL = "PENDING_2FA_EMAIL";
    public static final String PENDING_2FA_EXPIRES_AT = "PENDING_2FA_EXPIRES_AT";
    public static final String PENDING_2FA_ATTEMPTS = "PENDING_2FA_ATTEMPTS";
    private static final int MAX_2FA_ATTEMPTS = 5;
    public static final long CHALLENGE_TTL_SECONDS = 300;

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final TotpService totpService;
    private final SecretEncryptionService secretEncryptionService;
    private final AccountSecurityService accountSecurityService;
    private final LoginRateLimiterService rateLimiterService;
    private final SessionManagementService sessionManagementService;
    private final SecurityLogService securityLogService;
    private final boolean requireEmailVerification;

    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public LoginController(
            AuthenticationManager authenticationManager,
            UserRepository userRepository,
            TotpService totpService,
            SecretEncryptionService secretEncryptionService,
            AccountSecurityService accountSecurityService,
            LoginRateLimiterService rateLimiterService,
            SessionManagementService sessionManagementService,
            SecurityLogService securityLogService,
            @Value("${app.auth.require-email-verification:false}") boolean requireEmailVerification) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.totpService = totpService;
        this.secretEncryptionService = secretEncryptionService;
        this.accountSecurityService = accountSecurityService;
        this.rateLimiterService = rateLimiterService;
        this.sessionManagementService = sessionManagementService;
        this.securityLogService = securityLogService;
        this.requireEmailVerification = requireEmailVerification;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestParam String email,
            @RequestParam String password,
            HttpServletRequest request,
            HttpServletResponse response) {

        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String rateKey = request.getRemoteAddr() + "|" + normalizedEmail;

        if (rateLimiterService.isRateLimited(rateKey)) {
            securityLogService.logActivity(
                    normalizedEmail,
                    "LOGIN_RATE_LIMITED",
                    "Too many sign-in attempts within rate-limit window",
                    "FAILED"
            );
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Too many login attempts. Please wait a minute and try again.");
        }

        User existing = userRepository.findByEmail(email.trim()).orElse(null);
        if (existing != null && accountSecurityService.isAccountLocked(existing)) {
            long minutesLeft = Math.max(1,
                    ChronoUnit.MINUTES.between(java.time.LocalDateTime.now(), existing.getLockedUntil()) + 1);
            securityLogService.logActivity(
                    existing.getEmail(),
                    "LOGIN_BLOCKED_LOCKED",
                    "Sign-in rejected while account is temporarily locked",
                    "FAILED"
            );
            return ResponseEntity.status(HttpStatus.LOCKED)
                    .body("Account temporarily locked due to failed attempts. Try again in " + minutesLeft + " minute(s).");
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email.trim(), password)
            );

            User user = (authentication.getPrincipal() instanceof UserPrincipal principal)
                    ? principal.getUser()
                    : userRepository.findByEmail(email.trim()).orElse(null);

            if (user != null && requireEmailVerification && !user.isEmailVerified()) {
                SecurityContextHolder.clearContext();
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body("Please verify your email address before signing in.");
            }

            rateLimiterService.resetAttempts(rateKey);
            if (user != null) {
                accountSecurityService.resetFailedLogins(user);
            }

            HttpSession session = request.getSession(true);

            if (user != null && user.isTwoFactorEnabled()) {
                SecurityContextHolder.clearContext();
                session.setAttribute(PENDING_2FA_EMAIL, user.getEmail());
                session.setAttribute(PENDING_2FA_EXPIRES_AT, Instant.now().plusSeconds(CHALLENGE_TTL_SECONDS));
                session.setAttribute(PENDING_2FA_ATTEMPTS, 0);

                return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                        "twoFactorRequired", true,
                        "message", "Password verified. Enter the 6-digit OTP or a recovery code."
                ));
            }

            clearPendingTwoFactor(session);
            saveAuthenticationContext(authentication, request, response);
            if (user != null) {
                sessionManagementService.registerSession(user, request);
            }

            String actorEmail = user != null ? user.getEmail() : email.trim();
            String username = user != null ? user.getUsername() : "user";

            securityLogService.logActivity(
                    actorEmail,
                    "LOGIN_SUCCESS",
                    "Signed in successfully",
                    "SUCCESS"
            );

            return ResponseEntity.ok("Login successful! Welcome " + username);

        } catch (AuthenticationException e) {
            SecurityContextHolder.clearContext();
            rateLimiterService.recordAttempt(rateKey);
            accountSecurityService.recordFailedLogin(email);

            securityLogService.logActivity(
                    normalizedEmail,
                    "LOGIN_FAILED",
                    "Failed sign-in attempt: Invalid credentials",
                    "FAILED"
            );

            return ResponseEntity.badRequest()
                    .body("Invalid email or password.");
        }
    }

    @PostMapping("/login/verify-2fa")
    public ResponseEntity<String> verifyTwoFactor(
            @RequestParam String otp,
            HttpServletRequest request,
            HttpServletResponse response) {

        HttpSession session = request.getSession(false);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("2FA session expired. Please sign in again.");
        }

        String pendingEmail = (String) session.getAttribute(PENDING_2FA_EMAIL);
        Instant expiresAt = (Instant) session.getAttribute(PENDING_2FA_EXPIRES_AT);
        Integer attempts = (Integer) session.getAttribute(PENDING_2FA_ATTEMPTS);

        if (pendingEmail == null || expiresAt == null || Instant.now().isAfter(expiresAt)) {
            clearPendingTwoFactor(session);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("2FA verification window expired. Please sign in again.");
        }

        int attemptCount = attempts != null ? attempts : 0;
        if (attemptCount >= MAX_2FA_ATTEMPTS) {
            clearPendingTwoFactor(session);
            return ResponseEntity.badRequest()
                    .body("Too many invalid OTP attempts. Please sign in again.");
        }

        User user = userRepository.findByEmail(pendingEmail).orElse(null);
        if (user == null || !user.isTwoFactorEnabled()) {
            clearPendingTwoFactor(session);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("2FA challenge is invalid. Please sign in again.");
        }

        boolean totpValid = false;
        boolean secretDecryptionFailed = false;
        try {
            String rawSecret = secretEncryptionService.decryptSecret(user.getTwoFactorSecret());
            totpValid = totpService.verifyCode(rawSecret, otp);
        } catch (RuntimeException ex) {
            secretDecryptionFailed = true;
        }
        boolean recoveryValid = !totpValid && accountSecurityService.consumeRecoveryCode(user, otp);

        if (!totpValid && !recoveryValid) {
            if (secretDecryptionFailed) {
                securityLogService.logActivity(
                        user.getEmail(),
                        "TWO_FA_FAILED",
                        "2FA secret key unavailable after server key reset; recovery code required",
                        "FAILED"
                );
                return ResponseEntity.badRequest().body(
                        "2FA key is unavailable after a server restart. Enter one of your 8-character recovery codes to sign in.");
            }
            session.setAttribute(PENDING_2FA_ATTEMPTS, attemptCount + 1);
            securityLogService.logActivity(
                    user.getEmail(),
                    "TWO_FA_FAILED",
                    "Invalid 2FA OTP attempt (" + (attemptCount + 1) + "/" + MAX_2FA_ATTEMPTS + ")",
                    "FAILED"
            );
            return ResponseEntity.badRequest().body("Invalid 6-digit OTP or recovery code.");
        }

        clearPendingTwoFactor(session);
        UserPrincipal principal = new UserPrincipal(user);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities()
        );
        saveAuthenticationContext(authentication, request, response);
        sessionManagementService.registerSession(user, request);

        securityLogService.logActivity(
                user.getEmail(),
                "TWO_FA_VERIFIED",
                recoveryValid ? "Verified via single-use recovery code" : "Two-factor OTP verified during sign in",
                "SUCCESS"
        );
        securityLogService.logActivity(
                user.getEmail(),
                "LOGIN_SUCCESS",
                "Signed in with 2FA verification",
                "SUCCESS"
        );

        return ResponseEntity.ok("Login successful! Welcome " + user.getUsername());
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String actorEmail = (auth != null && auth.isAuthenticated()) ? auth.getName() : null;

        HttpSession session = request.getSession(false);
        if (session != null) {
            sessionManagementService.revokeSessionByHttpId(session.getId());
            session.invalidate();
        }
        SecurityContextHolder.clearContext();

        if (actorEmail != null && !"anonymousUser".equals(actorEmail)) {
            securityLogService.logActivity(
                    actorEmail,
                    "LOGOUT",
                    "Signed out of workspace",
                    "SUCCESS"
            );
        }

        return ResponseEntity.ok("Logout successful!");
    }

    private void saveAuthenticationContext(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    private void clearPendingTwoFactor(HttpSession session) {
        if (session != null) {
            session.removeAttribute(PENDING_2FA_EMAIL);
            session.removeAttribute(PENDING_2FA_EXPIRES_AT);
            session.removeAttribute(PENDING_2FA_ATTEMPTS);
        }
    }
}
