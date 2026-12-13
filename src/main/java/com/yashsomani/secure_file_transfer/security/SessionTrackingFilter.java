package com.yashsomani.secure_file_transfer.security;

import com.yashsomani.secure_file_transfer.service.SessionManagementService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Enforces server-side session revocation (e.g. "Logout from all sessions" or remote session revoke)
 * on every authenticated request.
 */
@Component
public class SessionTrackingFilter extends OncePerRequestFilter {

    private final SessionManagementService sessionManagementService;

    public SessionTrackingFilter(SessionManagementService sessionManagementService) {
        this.sessionManagementService = sessionManagementService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        HttpSession session = request.getSession(false);

        if (auth != null && auth.isAuthenticated() && session != null
                && !"anonymousUser".equals(auth.getName())) {
            String sessionId = session.getId();
            if (sessionManagementService.isSessionRevoked(sessionId)) {
                SecurityContextHolder.clearContext();
                session.invalidate();
                String uri = request.getRequestURI();
                if (uri != null && (uri.startsWith("/api/share-links/public/") || "/share-link.html".equals(uri))) {
                    filterChain.doFilter(request, response);
                    return;
                }
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"Session has been revoked. Please sign in again.\"}");
                return;
            }
            sessionManagementService.touchSession(sessionId);
        }

        filterChain.doFilter(request, response);
    }
}
