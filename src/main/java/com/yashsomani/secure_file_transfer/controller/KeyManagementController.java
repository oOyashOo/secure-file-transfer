package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.service.KeyManagementService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/security/keys")
public class KeyManagementController {

    private final KeyManagementService keyManagementService;

    public KeyManagementController(KeyManagementService keyManagementService) {
        this.keyManagementService = keyManagementService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getKeyStatus(Authentication authentication) throws Exception {
        return ResponseEntity.ok(keyManagementService.getKeyStatus(authentication.getName()));
    }

    @PostMapping("/rotate")
    public ResponseEntity<Map<String, Object>> rotateKeys(Authentication authentication) throws Exception {
        return ResponseEntity.ok(keyManagementService.rotateUserKeys(authentication.getName()));
    }
}
