package com.yashsomani.secure_file_transfer.entity;

import com.yashsomani.secure_file_transfer.User;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "security_activity_logs",
    indexes = {
        @Index(name = "idx_sec_log_user_created", columnList = "user_id, createdAt"),
        @Index(name = "idx_sec_log_email_created", columnList = "actorEmail, createdAt"),
        @Index(name = "idx_sec_log_file_created", columnList = "fileId, createdAt")
    }
)
public class SecurityActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 150)
    private String actorEmail;

    @Column(nullable = false, length = 40)
    private String action;

    @Column(nullable = false, length = 500)
    private String details;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(length = 64)
    private String ipAddress;

    @Column
    private Long fileId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public SecurityActivityLog() {
    }

    public SecurityActivityLog(
            User user,
            String actorEmail,
            String action,
            String details,
            String status,
            String ipAddress) {
        this(user, actorEmail, action, details, status, ipAddress, null);
    }

    public SecurityActivityLog(
            User user,
            String actorEmail,
            String action,
            String details,
            String status,
            String ipAddress,
            Long fileId) {
        this.user = user;
        this.actorEmail = actorEmail;
        this.action = action;
        this.details = details;
        this.status = status;
        this.ipAddress = ipAddress;
        this.fileId = fileId;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    public void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getActorEmail() {
        return actorEmail;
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

    public Long getFileId() {
        return fileId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
