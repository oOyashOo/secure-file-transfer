package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.dto.PageResponse;
import com.yashsomani.secure_file_transfer.dto.SecurityLogResponse;
import com.yashsomani.secure_file_transfer.service.MalwareScanService;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/security")
public class SecurityLogController {

    private final SecurityLogService securityLogService;
    private final MalwareScanService malwareScanService;

    public SecurityLogController(
            SecurityLogService securityLogService,
            MalwareScanService malwareScanService) {
        this.securityLogService = securityLogService;
        this.malwareScanService = malwareScanService;
    }

    @GetMapping("/scanner-status")
    public ResponseEntity<Map<String, Object>> getScannerStatus() {
        return ResponseEntity.ok(malwareScanService.getStatus());
    }

    @GetMapping("/logs")
    public ResponseEntity<List<SecurityLogResponse>> getSecurityLogs(
            @RequestParam(required = false) String action,
            Authentication authentication) {
        return ResponseEntity.ok(
                securityLogService.getLogsForUser(authentication.getName(), action)
        );
    }

    @GetMapping("/logs/paged")
    public ResponseEntity<PageResponse<SecurityLogResponse>> getSecurityLogsPaged(
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            Authentication authentication) {
        return ResponseEntity.ok(
                securityLogService.getLogsForUserPaged(authentication.getName(), action, page, size)
        );
    }
}
