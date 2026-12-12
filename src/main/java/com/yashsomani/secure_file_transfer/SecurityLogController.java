package com.yashsomani.secure_file_transfer;

import com.yashsomani.secure_file_transfer.dto.SecurityLogResponse;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/security")
public class SecurityLogController {

    private final SecurityLogService securityLogService;

    public SecurityLogController(SecurityLogService securityLogService) {
        this.securityLogService = securityLogService;
    }

    @GetMapping("/logs")
    public ResponseEntity<List<SecurityLogResponse>> getSecurityLogs(
            @RequestParam(required = false) String action,
            Authentication authentication) {
        return ResponseEntity.ok(
                securityLogService.getLogsForUser(authentication.getName(), action)
        );
    }
}
