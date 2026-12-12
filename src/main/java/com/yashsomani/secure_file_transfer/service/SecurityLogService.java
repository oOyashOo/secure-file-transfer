package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.SecurityLogResponse;
import com.yashsomani.secure_file_transfer.entity.SecurityActivityLog;
import com.yashsomani.secure_file_transfer.repository.SecurityLogRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Locale;

@Service
public class SecurityLogService {

    private final SecurityLogRepository securityLogRepository;
    private final UserRepository userRepository;

    public SecurityLogService(
            SecurityLogRepository securityLogRepository,
            UserRepository userRepository) {
        this.securityLogRepository = securityLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void logActivity(String email, String action, String details, String status) {
        String safeEmail = (email == null || email.isBlank()) ? "unknown" : email.trim();
        User user = userRepository.findByEmail(safeEmail).orElse(null);
        String ipAddress = resolveClientIp();

        SecurityActivityLog entry = new SecurityActivityLog(
                user,
                safeEmail,
                action,
                truncate(details, 500),
                status,
                ipAddress
        );

        securityLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<SecurityLogResponse> getLogsForUser(String email, String actionFilter) {
        String normalizedFilter = actionFilter == null ? "" : actionFilter.trim().toUpperCase(Locale.ROOT);

        List<SecurityActivityLog> logs;
        if (normalizedFilter.isEmpty() || "ALL".equals(normalizedFilter)) {
            logs = securityLogRepository.findTop100ByActorEmailIgnoreCaseOrderByCreatedAtDesc(email);
        } else {
            logs = securityLogRepository.findTop100ByActorEmailIgnoreCaseAndActionOrderByCreatedAtDesc(
                    email, normalizedFilter);
        }

        return logs.stream()
                .map(log -> new SecurityLogResponse(
                        log.getId(),
                        log.getAction(),
                        log.getDetails(),
                        log.getStatus(),
                        log.getIpAddress(),
                        log.getCreatedAt()
                ))
                .toList();
    }

    private String resolveClientIp() {
        try {
            var attributes = RequestContextHolder.getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes servletAttributes) {
                HttpServletRequest request = servletAttributes.getRequest();
                String forwarded = request.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                    return truncate(forwarded.split(",")[0].trim(), 64);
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
