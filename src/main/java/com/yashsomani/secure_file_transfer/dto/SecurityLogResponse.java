package com.yashsomani.secure_file_transfer.dto;

import java.time.LocalDateTime;

public class SecurityLogResponse {

    private Long id;
    private String action;
    private String details;
    private String status;
    private String ipAddress;
    private LocalDateTime createdAt;

    public SecurityLogResponse(
            Long id,
            String action,
            String details,
            String status,
            String ipAddress,
            LocalDateTime createdAt) {
        this.id = id;
        this.action = action;
        this.details = details;
        this.status = status;
        this.ipAddress = ipAddress;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getAction() {
        return action;
    }

    public String getDetails() {
        return details;
    }

    public String getStatus() {
        return status;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
