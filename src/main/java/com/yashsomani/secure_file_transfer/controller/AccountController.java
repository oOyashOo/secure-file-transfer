package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.UserProfileResponse;
import com.yashsomani.secure_file_transfer.dto.UserSessionResponse;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.service.AccountSecurityService;
import com.yashsomani.secure_file_transfer.service.SessionManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/auth")
public class AccountController {

    private final AccountSecurityService accountSecurityService;
    private final SessionManagementService sessionManagementService;
    private final UserRepository userRepository;
    private final boolean exposeDevTokens;

    public AccountController(
            AccountSecurityService accountSecurityService,
            SessionManagementService sessionManagementService,
            UserRepository userRepository,
            @Value("${app.auth.expose-dev-tokens:false}") boolean exposeDevTokens) {
        this.accountSecurityService = accountSecurityService;
        this.sessionManagementService = sessionManagementService;
        this.userRepository = userRepository;
        this.exposeDevTokens = exposeDevTokens;
    }

    @GetMapping("/profile")
    public ResponseEntity<UserProfileResponse> getProfile(Authentication authentication) {
        return ResponseEntity.ok(accountSecurityService.getProfile(authentication.getName()));
    }

    @PutMapping("/profile")
    public ResponseEntity<UserProfileResponse> updateProfile(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String displayName,
            Authentication authentication) {
        return ResponseEntity.ok(
                accountSecurityService.updateProfile(authentication.getName(), username, displayName)
        );
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(
            @RequestParam String currentPassword,
            @RequestParam String newPassword,
            HttpServletRequest request,
            Authentication authentication) {
        accountSecurityService.changePassword(
                authentication.getName(), currentPassword, newPassword, request);
        return ResponseEntity.ok(Map.of(
                "message", "Password updated successfully. Other active sessions have been signed out."
        ));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@RequestParam String token) {
        accountSecurityService.verifyEmailToken(token);
        return ResponseEntity.ok(Map.of("message", "Email verified successfully."));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, Object>> resendVerification(Authentication authentication) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new NoSuchElementException("User not found."));
        String token = accountSecurityService.createEmailVerificationToken(user);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Verification token generated.");
        if (exposeDevTokens) {
            body.put("devToken", token);
        }
        return ResponseEntity.ok(body);
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<Map<String, Object>> requestPasswordReset(@RequestParam String email) {
        String token = accountSecurityService.requestPasswordReset(email);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "If an account with that email exists, password reset instructions have been issued.");
        if (exposeDevTokens && token != null) {
            body.put("devToken", token);
        }
        return ResponseEntity.ok(body);
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Map<String, String>> confirmPasswordReset(
            @RequestParam String token,
            @RequestParam String newPassword) {
        accountSecurityService.confirmPasswordReset(token, newPassword);
        return ResponseEntity.ok(Map.of("message", "Password reset successful. Please sign in with your new password."));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<UserSessionResponse>> getActiveSessions(
            HttpServletRequest request,
            Authentication authentication) {
        HttpSession session = request.getSession(false);
        String currentId = session != null ? session.getId() : null;
        return ResponseEntity.ok(
                sessionManagementService.getActiveSessions(authentication.getName(), currentId)
        );
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Map<String, Object>> revokeSession(
            @PathVariable Long id,
            HttpServletRequest request,
            Authentication authentication) {
        HttpSession session = request.getSession(false);
        String currentId = session != null ? session.getId() : null;
        boolean revokedCurrent = sessionManagementService.revokeSession(id, authentication.getName(), currentId);
        if (revokedCurrent && session != null) {
            SecurityContextHolder.clearContext();
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of(
                "message", "Session revoked successfully.",
                "currentSessionRevoked", revokedCurrent
        ));
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Map<String, Object>> logoutAllSessions(
            HttpServletRequest request,
            Authentication authentication) {
        int count = sessionManagementService.revokeAllSessions(authentication.getName());
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(Map.of(
                "message", "Signed out of all active sessions.",
                "revokedCount", count
        ));
    }
}
