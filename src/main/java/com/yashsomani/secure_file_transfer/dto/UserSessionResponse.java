package com.yashsomani.secure_file_transfer.dto;

import java.time.LocalDateTime;

public class UserSessionResponse {

    private Long id;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime createdAt;
    private LocalDateTime lastAccessedAt;
    private boolean current;

    public UserSessionResponse(
            Long id,
            String ipAddress,
            String userAgent,
            LocalDateTime createdAt,
            LocalDateTime lastAccessedAt,
            boolean current) {
        this.id = id;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
        this.createdAt = createdAt;
        this.lastAccessedAt = lastAccessedAt;
        this.current = current;
    }

    public Long getId() {
        return id;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getLastAccessedAt() {
        return lastAccessedAt;
    }

    public boolean isCurrent() {
        return current;
    }
}
