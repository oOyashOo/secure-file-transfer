package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

/**
 * Resolves existing users or provisions new accounts authenticated via Google OpenID Connect.
 */
@Service
public class GoogleOAuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityLogService securityLogService;
    private final SecureRandom secureRandom = new SecureRandom();

    public GoogleOAuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            SecurityLogService securityLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.securityLogService = securityLogService;
    }

    @Transactional
    public User resolveOrProvisionGoogleUser(
            String sub,
            String email,
            boolean emailVerified,
            String fullName) {

        if (sub == null || sub.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("oauth_missing_claims");
        }
        if (!emailVerified) {
            throw new IllegalStateException("unverified_email");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String trimmedSub = sub.trim();

        User user = userRepository.findByGoogleSub(trimmedSub).orElse(null);
        if (user != null) {
            updateLinkedProfile(user, trimmedSub, fullName, false);
            return userRepository.save(user);
        }

        user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user != null) {
            if (user.getGoogleSub() != null && !user.getGoogleSub().isBlank()
                    && !user.getGoogleSub().equals(trimmedSub)) {
                throw new IllegalStateException("google_account_mismatch");
            }
            boolean firstLink = user.getGoogleSub() == null || user.getGoogleSub().isBlank();
            updateLinkedProfile(user, trimmedSub, fullName, true);
            User saved = userRepository.save(user);
            if (firstLink) {
                securityLogService.logActivity(
                        saved.getEmail(),
                        "GOOGLE_ACCOUNT_LINKED",
                        "Linked Google OpenID account to existing SecureVault user",
                        "SUCCESS"
                );
            }
            return saved;
        }

        User created = new User();
        created.setEmail(normalizedEmail);
        created.setUsername(generateUniqueUsername(fullName, normalizedEmail));
        created.setDisplayName(sanitizeDisplayName(fullName));
        created.setPassword(passwordEncoder.encode(generateRandomPassword()));
        created.setEmailVerified(true);
        created.setAuthProvider("GOOGLE");
        created.setGoogleSub(trimmedSub);

        User saved = userRepository.save(created);
        securityLogService.logActivity(
                saved.getEmail(),
                "ACCOUNT_CREATED_GOOGLE",
                "Provisioned new SecureVault account via Google Sign-In",
                "SUCCESS"
        );
        return saved;
    }

    private void updateLinkedProfile(User user, String sub, String fullName, boolean emailMatchLink) {
        user.setGoogleSub(sub);
        user.setEmailVerified(true);
        if ((user.getDisplayName() == null || user.getDisplayName().isBlank())
                && fullName != null && !fullName.isBlank()) {
            user.setDisplayName(sanitizeDisplayName(fullName));
        }
        if (emailMatchLink) {
            String current = user.getAuthProvider();
            if (current == null || current.isBlank() || "LOCAL".equalsIgnoreCase(current)) {
                user.setAuthProvider("LOCAL,GOOGLE");
            }
        }
    }

    private String sanitizeDisplayName(String fullName) {
        if (fullName == null) {
            return null;
        }
        String trimmed = fullName.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > 120 ? trimmed.substring(0, 120) : trimmed;
    }

    private String generateUniqueUsername(String fullName, String email) {
        String source = (fullName != null && !fullName.isBlank())
                ? fullName
                : email.substring(0, email.indexOf('@'));
        String cleaned = source.replaceAll("[^a-zA-Z0-9._-]", "");
        if (cleaned.length() < 3) {
            cleaned = "user" + cleaned;
        }
        if (cleaned.length() > 80) {
            cleaned = cleaned.substring(0, 80);
        }

        String candidate = cleaned;
        int attempt = 0;
        while (userRepository.existsByUsername(candidate)) {
            attempt++;
            String suffix = "_" + (100 + secureRandom.nextInt(8999));
            int maxPrefix = Math.min(cleaned.length(), 100 - suffix.length());
            candidate = cleaned.substring(0, maxPrefix) + suffix;
            if (attempt > 25) {
                candidate = "sv_" + Long.toString(Math.abs(secureRandom.nextLong()), 36);
            }
        }
        return candidate;
    }

    private String generateRandomPassword() {
        byte[] bytes = new byte[36];
        secureRandom.nextBytes(bytes);
        return "SvG@" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
