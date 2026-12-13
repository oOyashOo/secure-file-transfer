package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.repository.TwoFactorRecoveryCodeRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.service.AccountSecurityService;
import com.yashsomani.secure_file_transfer.service.NotificationService;
import com.yashsomani.secure_file_transfer.service.QrCodeService;
import com.yashsomani.secure_file_transfer.service.SecretEncryptionService;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;
import com.yashsomani.secure_file_transfer.service.TotpService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/auth/2fa")
public class TwoFactorController {

    private final UserRepository userRepository;
    private final TotpService totpService;
    private final SecretEncryptionService secretEncryptionService;
    private final QrCodeService qrCodeService;
    private final AccountSecurityService accountSecurityService;
    private final TwoFactorRecoveryCodeRepository recoveryCodeRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityLogService securityLogService;
    private final NotificationService notificationService;

    public TwoFactorController(
            UserRepository userRepository,
            TotpService totpService,
            SecretEncryptionService secretEncryptionService,
            QrCodeService qrCodeService,
            AccountSecurityService accountSecurityService,
            TwoFactorRecoveryCodeRepository recoveryCodeRepository,
            PasswordEncoder passwordEncoder,
            SecurityLogService securityLogService,
            NotificationService notificationService) {
        this.userRepository = userRepository;
        this.totpService = totpService;
        this.secretEncryptionService = secretEncryptionService;
        this.qrCodeService = qrCodeService;
        this.accountSecurityService = accountSecurityService;
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.passwordEncoder = passwordEncoder;
        this.securityLogService = securityLogService;
        this.notificationService = notificationService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus(Authentication authentication) {
        User user = getUser(authentication.getName());
        long remainingRecoveryCodes = user.isTwoFactorEnabled()
                ? recoveryCodeRepository.countByUserAndUsedFalse(user)
                : 0L;
        return ResponseEntity.ok(Map.of(
                "enabled", user.isTwoFactorEnabled(),
                "remainingRecoveryCodes", remainingRecoveryCodes
        ));
    }

    @PostMapping("/setup")
    @Transactional
    public ResponseEntity<Map<String, String>> setupTwoFactor(Authentication authentication) {
        User user = getUser(authentication.getName());
        String rawSecret = totpService.generateSecret();
        user.setPendingTwoFactorSecret(secretEncryptionService.encryptSecret(rawSecret));
        userRepository.save(user);

        String otpAuthUri = totpService.buildOtpAuthUri("SecureVault", user.getEmail(), rawSecret);
        String qrSvg = qrCodeService.generateQrSvg(otpAuthUri, 190);
        return ResponseEntity.ok(Map.of(
                "secret", rawSecret,
                "otpAuthUri", otpAuthUri,
                "qrSvg", qrSvg
        ));
    }

    @PostMapping("/enable")
    @Transactional
    public ResponseEntity<Map<String, Object>> enableTwoFactor(
            @RequestParam String otp,
            Authentication authentication) {
        User user = getUser(authentication.getName());
        String encryptedPending = user.getPendingTwoFactorSecret();

        if (encryptedPending == null || encryptedPending.isBlank()) {
            throw new IllegalArgumentException("Please start 2FA setup first.");
        }

        String rawPending = secretEncryptionService.decryptSecret(encryptedPending);
        if (!totpService.verifyCode(rawPending, otp)) {
            throw new IllegalArgumentException("Invalid 6-digit OTP code. Please try again.");
        }

        user.setTwoFactorSecret(secretEncryptionService.encryptSecret(rawPending));
        user.setPendingTwoFactorSecret(null);
        user.setTwoFactorEnabled(true);
        userRepository.save(user);

        List<String> recoveryCodes = accountSecurityService.generateAndStoreRecoveryCodes(user);

        notificationService.createNotification(
                user.getEmail(),
                "TWO_FACTOR_ENABLED",
                "Two-factor authentication has been enabled on your SecureVault account."
        );
        securityLogService.logActivity(
                user.getEmail(),
                "TWO_FA_ENABLED",
                "Enabled encrypted TOTP two-factor authentication",
                "SUCCESS"
        );

        return ResponseEntity.ok(Map.of(
                "enabled", true,
                "recoveryCodes", recoveryCodes,
                "message", "Two-factor authentication enabled successfully."
        ));
    }

    @PostMapping("/recovery-codes/regenerate")
    @Transactional
    public ResponseEntity<Map<String, Object>> regenerateRecoveryCodes(
            @RequestParam(required = false, defaultValue = "") String password,
            @RequestParam String otp,
            Authentication authentication) {
        User user = getUser(authentication.getName());
        if (!user.isTwoFactorEnabled()) {
            throw new IllegalArgumentException("Two-factor authentication is not enabled.");
        }
        if (!"GOOGLE".equalsIgnoreCase(user.getAuthProvider())
                && !passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Incorrect password.");
        }
        String rawSecret = secretEncryptionService.decryptSecret(user.getTwoFactorSecret());
        if (!totpService.verifyCode(rawSecret, otp)) {
            throw new IllegalArgumentException("Invalid 6-digit OTP code.");
        }

        List<String> recoveryCodes = accountSecurityService.generateAndStoreRecoveryCodes(user);
        securityLogService.logActivity(
                user.getEmail(),
                "TWO_FA_RECOVERY_REGENERATED",
                "Regenerated 2FA backup recovery codes",
                "SUCCESS"
        );

        return ResponseEntity.ok(Map.of(
                "recoveryCodes", recoveryCodes,
                "message", "New recovery codes generated. Previous unused codes are now invalid."
        ));
    }

    @PostMapping("/disable")
    @Transactional
    public ResponseEntity<Map<String, Object>> disableTwoFactor(
            @RequestParam(required = false, defaultValue = "") String password,
            @RequestParam String otp,
            Authentication authentication) {
        User user = getUser(authentication.getName());

        if (!user.isTwoFactorEnabled()) {
            throw new IllegalArgumentException("Two-factor authentication is already disabled.");
        }

        if (!"GOOGLE".equalsIgnoreCase(user.getAuthProvider())
                && !passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Incorrect password.");
        }

        boolean verified = false;
        try {
            String rawSecret = secretEncryptionService.decryptSecret(user.getTwoFactorSecret());
            verified = totpService.verifyCode(rawSecret, otp);
        } catch (RuntimeException ignored) {
            verified = false;
        }
        if (!verified && !accountSecurityService.consumeRecoveryCode(user, otp)) {
            throw new IllegalArgumentException("Invalid 6-digit OTP or recovery code.");
        }

        user.setTwoFactorEnabled(false);
        user.setTwoFactorSecret(null);
        user.setPendingTwoFactorSecret(null);
        userRepository.save(user);
        accountSecurityService.clearRecoveryCodes(user);

        notificationService.createNotification(
                user.getEmail(),
                "TWO_FACTOR_DISABLED",
                "Two-factor authentication was disabled on your SecureVault account."
        );
        securityLogService.logActivity(
                user.getEmail(),
                "TWO_FA_DISABLED",
                "Disabled TOTP two-factor authentication",
                "SUCCESS"
        );

        return ResponseEntity.ok(Map.of(
                "enabled", false,
                "message", "Two-factor authentication disabled."
        ));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
    }
}
