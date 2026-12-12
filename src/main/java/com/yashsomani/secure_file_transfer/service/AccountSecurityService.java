package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.UserProfileResponse;
import com.yashsomani.secure_file_transfer.entity.TwoFactorRecoveryCode;
import com.yashsomani.secure_file_transfer.entity.VerificationToken;
import com.yashsomani.secure_file_transfer.entity.VerificationToken.TokenType;
import com.yashsomani.secure_file_transfer.repository.TwoFactorRecoveryCodeRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.repository.VerificationTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
public class AccountSecurityService {

    private static final Logger logger = LoggerFactory.getLogger(AccountSecurityService.class);
    private static final String RECOVERY_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int RECOVERY_CODE_COUNT = 8;

    private final UserRepository userRepository;
    private final VerificationTokenRepository tokenRepository;
    private final TwoFactorRecoveryCodeRepository recoveryCodeRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final SecurityLogService securityLogService;
    private final SessionManagementService sessionManagementService;
    private final int maxFailedLogins;
    private final int lockoutMinutes;
    private final SecureRandom secureRandom = new SecureRandom();

    public AccountSecurityService(
            UserRepository userRepository,
            VerificationTokenRepository tokenRepository,
            TwoFactorRecoveryCodeRepository recoveryCodeRepository,
            PasswordEncoder passwordEncoder,
            NotificationService notificationService,
            SecurityLogService securityLogService,
            SessionManagementService sessionManagementService,
            @Value("${app.security.max-failed-logins:5}") int maxFailedLogins,
            @Value("${app.security.lockout-minutes:15}") int lockoutMinutes) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
        this.securityLogService = securityLogService;
        this.sessionManagementService = sessionManagementService;
        this.maxFailedLogins = Math.max(3, maxFailedLogins);
        this.lockoutMinutes = Math.max(1, lockoutMinutes);
    }

    public void validateStrongPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password is required.");
        }
        if (password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException("Password must be between 8 and 128 characters.");
        }
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasSpecial = password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));
        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            throw new IllegalArgumentException(
                    "Password must include uppercase, lowercase, a number, and a special character.");
        }
    }

    @Transactional
    public void recordFailedLogin(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        userRepository.findByEmail(email.trim()).ifPresent(user -> {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= maxFailedLogins) {
                user.setLockedUntil(LocalDateTime.now().plusMinutes(lockoutMinutes));
                userRepository.save(user);
                securityLogService.logActivity(
                        user.getEmail(),
                        "ACCOUNT_LOCKED",
                        "Account temporarily locked for " + lockoutMinutes + " minutes after " + attempts + " failed logins",
                        "FAILED"
                );
                notificationService.createNotification(
                        user.getEmail(),
                        "LOGIN_SECURITY_ALERT",
                        "Multiple failed sign-in attempts detected. Your account was temporarily locked for "
                                + lockoutMinutes + " minutes."
                );
            } else {
                userRepository.save(user);
            }
        });
    }

    @Transactional
    public void resetFailedLogins(User user) {
        if (user.getFailedLoginAttempts() > 0 || user.getLockedUntil() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        }
    }

    public boolean isAccountLocked(User user) {
        return user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public UserProfileResponse getProfile(String email) {
        User user = getUser(email);
        long recoveryRemaining = recoveryCodeRepository.countByUserAndUsedFalse(user);
        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                user.isEmailVerified(),
                user.isTwoFactorEnabled(),
                recoveryRemaining,
                user.getCreatedAt()
        );
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public UserProfileResponse updateProfile(String email, String username, String displayName) {
        User user = getUser(email);

        if (username != null && !username.isBlank()) {
            String trimmedUsername = username.trim();
            if (trimmedUsername.length() < 3 || trimmedUsername.length() > 100) {
                throw new IllegalArgumentException("Username must be between 3 and 100 characters.");
            }
            if (!trimmedUsername.equals(user.getUsername())
                    && userRepository.existsByUsername(trimmedUsername)) {
                throw new IllegalArgumentException("Username is already taken.");
            }
            user.setUsername(trimmedUsername);
        }

        if (displayName != null) {
            String trimmedDisplay = displayName.trim();
            if (trimmedDisplay.length() > 120) {
                throw new IllegalArgumentException("Display name must not exceed 120 characters.");
            }
            user.setDisplayName(trimmedDisplay.isEmpty() ? null : trimmedDisplay);
        }

        userRepository.save(user);
        securityLogService.logActivity(
                user.getEmail(),
                "PROFILE_UPDATED",
                "Updated profile settings",
                "SUCCESS"
        );
        return getProfile(email);
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public void changePassword(
            String email,
            String currentPassword,
            String newPassword,
            HttpServletRequest request) {

        User user = getUser(email);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        validateStrongPassword(newPassword);
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new IllegalArgumentException("New password must differ from current password.");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        HttpSession session = request != null ? request.getSession(false) : null;
        sessionManagementService.revokeOtherSessions(user, session != null ? session.getId() : null);

        notificationService.createNotification(
                user.getEmail(),
                "PASSWORD_CHANGED",
                "Your SecureVault password was changed. Other active sessions were signed out."
        );
        securityLogService.logActivity(
                user.getEmail(),
                "PASSWORD_CHANGED",
                "Account password changed",
                "SUCCESS"
        );
    }

    @Transactional
    public String createEmailVerificationToken(User user) {
        tokenRepository.deleteByUserAndTokenType(user, TokenType.EMAIL_VERIFY);
        String rawToken = generateSecureToken();
        tokenRepository.save(new VerificationToken(
                user,
                TokenType.EMAIL_VERIFY,
                sha256Hex(rawToken),
                LocalDateTime.now().plusHours(24)
        ));
        logger.info("Email verification token issued for userId={} (valid 24h)", user.getId());
        return rawToken;
    }

    @Transactional
    public void verifyEmailToken(String rawToken) {
        VerificationToken token = validateToken(rawToken, TokenType.EMAIL_VERIFY);
        User user = token.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        token.setUsed(true);
        tokenRepository.save(token);

        securityLogService.logActivity(
                user.getEmail(),
                "EMAIL_VERIFIED",
                "Verified email address",
                "SUCCESS"
        );
    }

    @Transactional
    public String requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email address is required.");
        }
        User user = userRepository.findByEmail(email.trim()).orElse(null);
        if (user == null) {
            return null;
        }
        tokenRepository.deleteByUserAndTokenType(user, TokenType.PASSWORD_RESET);
        String rawToken = generateSecureToken();
        tokenRepository.save(new VerificationToken(
                user,
                TokenType.PASSWORD_RESET,
                sha256Hex(rawToken),
                LocalDateTime.now().plusMinutes(15)
        ));

        securityLogService.logActivity(
                user.getEmail(),
                "PASSWORD_RESET_REQUESTED",
                "Password reset token requested",
                "SUCCESS"
        );
        logger.info("Password reset token issued for userId={} (valid 15m)", user.getId());
        return rawToken;
    }

    @Transactional
    public void confirmPasswordReset(String rawToken, String newPassword) {
        validateStrongPassword(newPassword);
        VerificationToken token = validateToken(rawToken, TokenType.PASSWORD_RESET);
        User user = token.getUser();

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        token.setUsed(true);
        tokenRepository.save(token);

        sessionManagementService.revokeAllSessions(user.getEmail());

        notificationService.createNotification(
                user.getEmail(),
                "PASSWORD_CHANGED",
                "Your password was reset. All active sessions have been signed out."
        );
        securityLogService.logActivity(
                user.getEmail(),
                "PASSWORD_RESET_COMPLETED",
                "Password reset completed via verification token",
                "SUCCESS"
        );
    }

    @Transactional
    public List<String> generateAndStoreRecoveryCodes(User user) {
        recoveryCodeRepository.deleteByUser(user);
        List<String> plaintextCodes = new ArrayList<>(RECOVERY_CODE_COUNT);
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            String raw = generateRecoveryCode();
            plaintextCodes.add(raw);
            recoveryCodeRepository.save(new TwoFactorRecoveryCode(
                    user,
                    passwordEncoder.encode(normalizeRecoveryCode(raw))
            ));
        }
        return plaintextCodes;
    }

    @Transactional
    public boolean consumeRecoveryCode(User user, String submittedCode) {
        if (submittedCode == null || submittedCode.isBlank()) {
            return false;
        }
        String normalized = normalizeRecoveryCode(submittedCode);
        List<TwoFactorRecoveryCode> available = recoveryCodeRepository.findByUserAndUsedFalse(user);
        for (TwoFactorRecoveryCode code : available) {
            if (passwordEncoder.matches(normalized, code.getCodeHash())) {
                code.setUsed(true);
                recoveryCodeRepository.save(code);
                return true;
            }
        }
        return false;
    }

    @Transactional
    public void clearRecoveryCodes(User user) {
        recoveryCodeRepository.deleteByUser(user);
    }

    private VerificationToken validateToken(String rawToken, TokenType type) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Verification token is required.");
        }
        VerificationToken token = tokenRepository.findByTokenHashAndTokenType(sha256Hex(rawToken.trim()), type)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired verification token."));
        if (token.isUsed() || token.isExpired()) {
            throw new IllegalArgumentException("Invalid or expired verification token.");
        }
        return token;
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String generateRecoveryCode() {
        StringBuilder sb = new StringBuilder(9);
        for (int i = 0; i < 8; i++) {
            if (i == 4) sb.append('-');
            sb.append(RECOVERY_CHARS.charAt(secureRandom.nextInt(RECOVERY_CHARS.length())));
        }
        return sb.toString();
    }

    private String normalizeRecoveryCode(String code) {
        return code.trim().replace("-", "").replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
    }
}
