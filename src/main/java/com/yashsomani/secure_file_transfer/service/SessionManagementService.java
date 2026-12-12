package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.UserSessionResponse;
import com.yashsomani.secure_file_transfer.entity.UserSession;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.repository.UserSessionRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class SessionManagementService {

    private final UserSessionRepository userSessionRepository;
    private final UserRepository userRepository;
    private final boolean trustProxyHeaders;

    public SessionManagementService(
            UserSessionRepository userSessionRepository,
            UserRepository userRepository,
            @Value("${app.security.trust-proxy-headers:false}") boolean trustProxyHeaders) {
        this.userSessionRepository = userSessionRepository;
        this.userRepository = userRepository;
        this.trustProxyHeaders = trustProxyHeaders;
    }

    @Transactional
    public void registerSession(User user, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        String sessionId = session.getId();
        String ip = resolveClientIp(request);
        String ua = truncate(request.getHeader("User-Agent"), 300);

        UserSession existing = userSessionRepository.findBySessionId(sessionId).orElse(null);
        if (existing != null) {
            existing.setRevoked(false);
            existing.setLastAccessedAt(LocalDateTime.now());
            userSessionRepository.save(existing);
            return;
        }

        userSessionRepository.save(new UserSession(sessionId, user, ip, ua));
    }

    @Transactional
    public void revokeSessionByHttpId(String sessionId) {
        if (sessionId == null) {
            return;
        }
        userSessionRepository.findBySessionId(sessionId).ifPresent(s -> {
            s.setRevoked(true);
            userSessionRepository.save(s);
        });
    }

    @Transactional(readOnly = true)
    public boolean isSessionRevoked(String sessionId) {
        if (sessionId == null) {
            return false;
        }
        return userSessionRepository.findBySessionId(sessionId)
                .map(UserSession::isRevoked)
                .orElse(false);
    }

    @Transactional
    public void touchSession(String sessionId) {
        if (sessionId == null) {
            return;
        }
        userSessionRepository.findBySessionId(sessionId).ifPresent(s -> {
            if (!s.isRevoked()) {
                s.setLastAccessedAt(LocalDateTime.now());
            }
        });
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<UserSessionResponse> getActiveSessions(String email, String currentSessionId) {
        User user = getUser(email);
        return userSessionRepository.findByUserAndRevokedFalseOrderByLastAccessedAtDesc(user)
                .stream()
                .map(s -> new UserSessionResponse(
                        s.getId(),
                        s.getIpAddress(),
                        s.getUserAgent(),
                        s.getCreatedAt(),
                        s.getLastAccessedAt(),
                        s.getSessionId().equals(currentSessionId)
                ))
                .toList();
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public boolean revokeSession(Long id, String email, String currentSessionId) {
        User user = getUser(email);
        UserSession session = userSessionRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new NoSuchElementException("Session not found."));
        session.setRevoked(true);
        userSessionRepository.save(session);
        return session.getSessionId().equals(currentSessionId);
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public int revokeAllSessions(String email) {
        User user = getUser(email);
        return userSessionRepository.revokeAllForUser(user);
    }

    @Transactional
    public int revokeOtherSessions(User user, String currentSessionId) {
        if (currentSessionId == null) {
            return userSessionRepository.revokeAllForUser(user);
        }
        return userSessionRepository.revokeOtherSessionsForUser(user, currentSessionId);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (trustProxyHeaders) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return truncate(forwarded.split(",")[0].trim(), 64);
            }
        }
        return truncate(request.getRemoteAddr(), 64);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return "Unknown";
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
