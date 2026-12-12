package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.dto.StorageAnalyticsResponse;
import com.yashsomani.secure_file_transfer.service.StorageAnalyticsService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class StorageAnalyticsController {

    private final StorageAnalyticsService storageAnalyticsService;

    public StorageAnalyticsController(StorageAnalyticsService storageAnalyticsService) {
        this.storageAnalyticsService = storageAnalyticsService;
    }

    @GetMapping("/storage")
    public ResponseEntity<StorageAnalyticsResponse> getStorageAnalytics(Authentication authentication) {
        return ResponseEntity.ok(
                storageAnalyticsService.getStorageAnalytics(authentication.getName())
        );
    }
}
