
package com.yashsomani.secure_file_transfer.entity;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.FileMetadata;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "file_shares",
    indexes = {
        @Index(name = "idx_share_recipient_active", columnList = "recipient_id, revoked, expiresAt"),
        @Index(name = "idx_share_sender_active", columnList = "sender_id, revoked")
    }
)
public class FileShare {

    public enum SharePermission {
        DOWNLOAD,
        VIEW_ONLY
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "file_id", nullable = false)
    private FileMetadata file;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Column(nullable = false)
    private LocalDateTime sharedAt;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(nullable = true)
    private LocalDateTime expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) default 'DOWNLOAD'")
    private SharePermission permission = SharePermission.DOWNLOAD;

    @Column
    private Integer maxDownloads;

    @Column(nullable = false, columnDefinition = "int default 0")
    private int downloadCount = 0;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean expiryNotified = false;

    @PrePersist
    protected void onCreate() {
        sharedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public FileMetadata getFile() {
        return file;
    }

    public void setFile(FileMetadata file) {
        this.file = file;
    }

    public User getSender() {
        return sender;
    }

    public void setSender(User sender) {
        this.sender = sender;
    }

    public User getRecipient() {
        return recipient;
    }

    public void setRecipient(User recipient) {
        this.recipient = recipient;
    }

    public LocalDateTime getSharedAt() {
        return sharedAt;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public void setRevoked(boolean revoked) {
        this.revoked = revoked;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    @Transient
    public boolean isExpired() {
        return expiresAt != null && !expiresAt.isAfter(LocalDateTime.now());
    }

    @Transient
    public boolean isDownloadLimitReached() {
        return maxDownloads != null && downloadCount >= maxDownloads;
    }

    public SharePermission getPermission() {
        return permission;
    }

    public void setPermission(SharePermission permission) {
        this.permission = permission != null ? permission : SharePermission.DOWNLOAD;
    }

    public Integer getMaxDownloads() {
        return maxDownloads;
    }

    public void setMaxDownloads(Integer maxDownloads) {
        this.maxDownloads = maxDownloads;
    }

    public int getDownloadCount() {
        return downloadCount;
    }

    public void setDownloadCount(int downloadCount) {
        this.downloadCount = downloadCount;
    }

    public void incrementDownloadCount() {
        this.downloadCount++;
    }

    public boolean isExpiryNotified() {
        return expiryNotified;
    }

    public void setExpiryNotified(boolean expiryNotified) {
        this.expiryNotified = expiryNotified;
    }
}

