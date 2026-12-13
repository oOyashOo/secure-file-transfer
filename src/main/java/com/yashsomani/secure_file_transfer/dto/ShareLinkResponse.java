package com.yashsomani.secure_file_transfer.dto;

import java.time.Instant;

public class ShareLinkResponse {

    private Long id;
    private Long fileId;
    private String fileName;
    private String permission;
    private boolean passwordProtected;
    private Instant expiresAt;
    private boolean expired;
    private boolean revoked;
    private Integer maxDownloads;
    private int downloadCount;
    private Instant createdAt;
    private String shareUrl;
    private String qrSvg;

    public ShareLinkResponse(
            Long id,
            Long fileId,
            String fileName,
            String permission,
            boolean passwordProtected,
            Instant expiresAt,
            boolean expired,
            boolean revoked,
            Integer maxDownloads,
            int downloadCount,
            Instant createdAt,
            String shareUrl,
            String qrSvg) {
        this.id = id;
        this.fileId = fileId;
        this.fileName = fileName;
        this.permission = permission;
        this.passwordProtected = passwordProtected;
        this.expiresAt = expiresAt;
        this.expired = expired;
        this.revoked = revoked;
        this.maxDownloads = maxDownloads;
        this.downloadCount = downloadCount;
        this.createdAt = createdAt;
        this.shareUrl = shareUrl;
        this.qrSvg = qrSvg;
    }

    public Long getId() { return id; }
    public Long getFileId() { return fileId; }
    public String getFileName() { return fileName; }
    public String getPermission() { return permission; }
    public boolean isPasswordProtected() { return passwordProtected; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isExpired() { return expired; }
    public boolean isRevoked() { return revoked; }
    public Integer getMaxDownloads() { return maxDownloads; }
    public int getDownloadCount() { return downloadCount; }
    public Instant getCreatedAt() { return createdAt; }
    public String getShareUrl() { return shareUrl; }
    public String getQrSvg() { return qrSvg; }
}
