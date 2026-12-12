package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class AuthMeController {

    private final UserRepository userRepository;

    public AuthMeController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/api/auth/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {

        if (authentication == null ||
            !authentication.isAuthenticated()) {
            return ResponseEntity.status(401)
                    .body("Not logged in");
        }

        User user = userRepository.findByEmail(authentication.getName()).orElse(null);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", authentication.getName());
        body.put("username", user != null ? user.getUsername() : authentication.getName());
        body.put("twoFactorEnabled", user != null && user.isTwoFactorEnabled());

        return ResponseEntity.ok(body);
    }
}
