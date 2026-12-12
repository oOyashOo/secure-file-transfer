package com.yashsomani.secure_file_transfer;

import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;
import com.yashsomani.secure_file_transfer.service.TotpService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/2fa")
public class TwoFactorController {

    private final UserRepository userRepository;
    private final TotpService totpService;
    private final PasswordEncoder passwordEncoder;
    private final SecurityLogService securityLogService;

    public TwoFactorController(
            UserRepository userRepository,
            TotpService totpService,
            PasswordEncoder passwordEncoder,
            SecurityLogService securityLogService) {
        this.userRepository = userRepository;
        this.totpService = totpService;
        this.passwordEncoder = passwordEncoder;
        this.securityLogService = securityLogService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus(Authentication authentication) {
        User user = getUser(authentication.getName());
        return ResponseEntity.ok(Map.of("enabled", user.isTwoFactorEnabled()));
    }

    @PostMapping("/setup")
    @Transactional
    public ResponseEntity<Map<String, String>> setupTwoFactor(Authentication authentication) {
        User user = getUser(authentication.getName());
        String secret = totpService.generateSecret();
        user.setPendingTwoFactorSecret(secret);
        userRepository.save(user);

        String otpAuthUri = totpService.buildOtpAuthUri("SecureVault", user.getEmail(), secret);
        return ResponseEntity.ok(Map.of(
                "secret", secret,
                "otpAuthUri", otpAuthUri
        ));
    }

    @PostMapping("/enable")
    @Transactional
    public ResponseEntity<Map<String, Object>> enableTwoFactor(
            @RequestParam String otp,
            Authentication authentication) {
        User user = getUser(authentication.getName());
        String pendingSecret = user.getPendingTwoFactorSecret();

        if (pendingSecret == null || pendingSecret.isBlank()) {
            throw new IllegalArgumentException("Please start 2FA setup first.");
        }

        if (!totpService.verifyCode(pendingSecret, otp)) {
            throw new IllegalArgumentException("Invalid 6-digit OTP code. Please try again.");
        }

        user.setTwoFactorSecret(pendingSecret);
        user.setPendingTwoFactorSecret(null);
        user.setTwoFactorEnabled(true);
        userRepository.save(user);

        securityLogService.logActivity(
                user.getEmail(),
                "TWO_FA_ENABLED",
                "Enabled TOTP two-factor authentication",
                "SUCCESS"
        );

        return ResponseEntity.ok(Map.of(
                "enabled", true,
                "message", "Two-factor authentication enabled successfully."
        ));
    }

    @PostMapping("/disable")
    @Transactional
    public ResponseEntity<Map<String, Object>> disableTwoFactor(
            @RequestParam String password,
            @RequestParam String otp,
            Authentication authentication) {
        User user = getUser(authentication.getName());

        if (!user.isTwoFactorEnabled()) {
            throw new IllegalArgumentException("Two-factor authentication is already disabled.");
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Incorrect password.");
        }

        if (!totpService.verifyCode(user.getTwoFactorSecret(), otp)) {
            throw new IllegalArgumentException("Invalid 6-digit OTP code.");
        }

        user.setTwoFactorEnabled(false);
        user.setTwoFactorSecret(null);
        user.setPendingTwoFactorSecret(null);
        userRepository.save(user);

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
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
    }
}
