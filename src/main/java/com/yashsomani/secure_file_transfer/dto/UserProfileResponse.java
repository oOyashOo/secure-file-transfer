package com.yashsomani.secure_file_transfer.dto;

import java.time.LocalDateTime;

public class UserProfileResponse {

    private Long id;
    private String username;
    private String displayName;
    private String email;
    private boolean emailVerified;
    private boolean twoFactorEnabled;
    private long remainingRecoveryCodes;
    private LocalDateTime createdAt;

    public UserProfileResponse(
            Long id,
            String username,
            String displayName,
            String email,
            boolean emailVerified,
            boolean twoFactorEnabled,
            long remainingRecoveryCodes,
            LocalDateTime createdAt) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.email = email;
        this.emailVerified = emailVerified;
        this.twoFactorEnabled = twoFactorEnabled;
        this.remainingRecoveryCodes = remainingRecoveryCodes;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEmail() {
        return email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public boolean isTwoFactorEnabled() {
        return twoFactorEnabled;
    }

    public long getRemainingRecoveryCodes() {
        return remainingRecoveryCodes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
