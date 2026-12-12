package com.yashsomani.secure_file_transfer.entity;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.FileShare.SharePermission;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "share_links",
    indexes = {
        @Index(name = "idx_share_link_token_hash", columnList = "tokenHash", unique = true),
        @Index(name = "idx_share_link_owner", columnList = "owner_id, revoked")
    }
)
public class ShareLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "file_id", nullable = false)
    private FileMetadata file;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SharePermission permission = SharePermission.DOWNLOAD;

    @Column(length = 120)
    private String passwordHash;

    @Column
    private LocalDateTime expiresAt;

    @Column
    private Integer maxDownloads;

    @Column(nullable = false)
    private int downloadCount = 0;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime lastAccessedAt;

    public ShareLink() {
    }

    public ShareLink(
            String tokenHash,
            FileMetadata file,
            User owner,
            SharePermission permission,
            String passwordHash,
            LocalDateTime expiresAt,
            Integer maxDownloads) {
        this.tokenHash = tokenHash;
        this.file = file;
        this.owner = owner;
        this.permission = permission != null ? permission : SharePermission.DOWNLOAD;
        this.passwordHash = passwordHash;
        this.expiresAt = expiresAt;
        this.maxDownloads = maxDownloads;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getTokenHash() { return tokenHash; }
    public FileMetadata getFile() { return file; }
    public User getOwner() { return owner; }
    public SharePermission getPermission() { return permission; }
    public String getPasswordHash() { return passwordHash; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public Integer getMaxDownloads() { return maxDownloads; }
    public int getDownloadCount() { return downloadCount; }
    public void incrementDownloadCount() { this.downloadCount++; }
    public boolean isRevoked() { return revoked; }
    public void setRevoked(boolean revoked) { this.revoked = revoked; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastAccessedAt() { return lastAccessedAt; }
    public void setLastAccessedAt(LocalDateTime lastAccessedAt) { this.lastAccessedAt = lastAccessedAt; }

    @Transient
    public boolean isExpired() {
        return expiresAt != null && !expiresAt.isAfter(LocalDateTime.now());
    }

    @Transient
    public boolean isDownloadLimitReached() {
        return maxDownloads != null && downloadCount >= maxDownloads;
    }

    @Transient
    public boolean isPasswordProtected() {
        return passwordHash != null && !passwordHash.isBlank();
    }
}
