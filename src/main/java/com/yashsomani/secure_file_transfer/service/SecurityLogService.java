package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.PageResponse;
import com.yashsomani.secure_file_transfer.dto.SecurityLogResponse;
import com.yashsomani.secure_file_transfer.entity.SecurityActivityLog;
import com.yashsomani.secure_file_transfer.repository.SecurityLogRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class SecurityLogService {

    private final SecurityLogRepository securityLogRepository;
    private final UserRepository userRepository;
    private final boolean trustProxyHeaders;

    public SecurityLogService(
            SecurityLogRepository securityLogRepository,
            UserRepository userRepository,
            @Value("${app.security.trust-proxy-headers:false}") boolean trustProxyHeaders) {
        this.securityLogRepository = securityLogRepository;
        this.userRepository = userRepository;
        this.trustProxyHeaders = trustProxyHeaders;
    }

    @Transactional
    public void logActivity(String email, String action, String details, String status) {
        logFileActivity(email, action, details, status, null);
    }

    @Transactional
    public void logFileActivity(String email, String action, String details, String status, Long fileId) {
        String safeEmail = (email == null || email.isBlank()) ? "unknown" : email.trim();
        User user = userRepository.findByEmail(safeEmail).orElse(null);
        String ipAddress = resolveClientIp();

        SecurityActivityLog entry = new SecurityActivityLog(
                user,
                safeEmail,
                action,
                truncate(details, 500),
                status,
                ipAddress,
                fileId
        );

        securityLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<SecurityLogResponse> getTimelineForFile(Long fileId) {
        return securityLogRepository.findTop100ByFileIdOrderByCreatedAtDesc(fileId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<SecurityLogResponse> getLogsForUser(String email, String actionFilter) {
        String normalizedFilter = normalizeActionFilter(actionFilter);

        List<SecurityActivityLog> logs;
        if (normalizedFilter.isEmpty() || "ALL".equals(normalizedFilter)) {
            logs = securityLogRepository.findTop100ByActorEmailIgnoreCaseOrderByCreatedAtDesc(email);
        } else {
            logs = securityLogRepository.findTop100ByActorEmailIgnoreCaseAndActionOrderByCreatedAtDesc(
                    email, normalizedFilter);
        }

        return logs.stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public PageResponse<SecurityLogResponse> getLogsForUserPaged(
            String email, String actionFilter, int page, int size) {

        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        String normalizedFilter = normalizeActionFilter(actionFilter);
        Page<SecurityActivityLog> result;

        if (normalizedFilter.isEmpty() || "ALL".equals(normalizedFilter)) {
            result = securityLogRepository.findByActorEmailIgnoreCaseOrderByCreatedAtDesc(email, pageable);
        } else {
            result = securityLogRepository.findByActorEmailIgnoreCaseAndActionOrderByCreatedAtDesc(
                    email, normalizedFilter, pageable);
        }

        return PageResponse.from(result.map(this::toResponse));
    }

    @Transactional
    public long purgeLogsOlderThanDays(int retentionDays) {
        if (retentionDays <= 0) {
            return 0L;
        }
        return securityLogRepository.deleteByCreatedAtBefore(LocalDateTime.now().minusDays(retentionDays));
    }

    private String normalizeActionFilter(String actionFilter) {
        if (actionFilter == null) {
            return "";
        }
        String norm = actionFilter.trim().toUpperCase(Locale.ROOT);
        if ("FILE_REVOKE".equals(norm)) {
            return "SHARE_REVOKE";
        }
        if ("TWO_FACTOR_ENABLED".equals(norm)) {
            return "TWO_FA_ENABLED";
        }
        return norm;
    }

    private SecurityLogResponse toResponse(SecurityActivityLog log) {
        return new SecurityLogResponse(
                log.getId(),
                log.getAction(),
                log.getDetails(),
                log.getStatus(),
                log.getIpAddress(),
                log.getCreatedAt()
        );
    }

    private String resolveClientIp() {
        try {
            var attributes = RequestContextHolder.getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes servletAttributes) {
                HttpServletRequest request = servletAttributes.getRequest();
                if (trustProxyHeaders) {
                    String forwarded = request.getHeader("X-Forwarded-For");
                    if (forwarded != null && !forwarded.isBlank()) {
                        return truncate(forwarded.split(",")[0].trim(), 64);
                    }
                }
                return truncate(request.getRemoteAddr(), 64);
            }
        } catch (Exception ignored) {
        }
        return "system";
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return "";
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
