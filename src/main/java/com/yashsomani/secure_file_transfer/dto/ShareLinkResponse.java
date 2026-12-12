package com.yashsomani.secure_file_transfer.dto;

import java.time.LocalDateTime;

public class ShareLinkResponse {

    private Long id;
    private Long fileId;
    private String fileName;
    private String permission;
    private boolean passwordProtected;
    private LocalDateTime expiresAt;
    private boolean expired;
    private boolean revoked;
    private Integer maxDownloads;
    private int downloadCount;
    private LocalDateTime createdAt;
    private String shareUrl;
    private String qrSvg;

    public ShareLinkResponse(
            Long id,
            Long fileId,
            String fileName,
            String permission,
            boolean passwordProtected,
            LocalDateTime expiresAt,
            boolean expired,
            boolean revoked,
            Integer maxDownloads,
            int downloadCount,
            LocalDateTime createdAt,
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
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public boolean isExpired() { return expired; }
    public boolean isRevoked() { return revoked; }
    public Integer getMaxDownloads() { return maxDownloads; }
    public int getDownloadCount() { return downloadCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getShareUrl() { return shareUrl; }
    public String getQrSvg() { return qrSvg; }
}
