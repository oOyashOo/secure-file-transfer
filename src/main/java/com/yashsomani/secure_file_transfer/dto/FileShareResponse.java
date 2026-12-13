package com.yashsomani.secure_file_transfer.dto;

import java.time.Instant;

public class FileShareResponse {

    private Long shareId;
    private Long fileId;
    private String fileName;
    private String contentType;
    private Long fileSize;
    private String senderUsername;
    private String recipientUsername;
    private Instant sharedAt;
    private Instant expiresAt;
    private boolean expired;
    private boolean revoked;
    private String permission;
    private Integer maxDownloads;
    private int downloadCount;

    public FileShareResponse(
            Long shareId,
            Long fileId,
            String fileName,
            String contentType,
            Long fileSize,
            String senderUsername,
            String recipientUsername,
            Instant sharedAt,
            Instant expiresAt,
            boolean expired) {
        this(shareId, fileId, fileName, contentType, fileSize, senderUsername, recipientUsername,
                sharedAt, expiresAt, expired, false, "DOWNLOAD", null, 0);
    }

    public FileShareResponse(
            Long shareId,
            Long fileId,
            String fileName,
            String contentType,
            Long fileSize,
            String senderUsername,
            String recipientUsername,
            Instant sharedAt,
            Instant expiresAt,
            boolean expired,
            boolean revoked,
            String permission,
            Integer maxDownloads,
            int downloadCount) {

        this.shareId = shareId;
        this.fileId = fileId;
        this.fileName = fileName;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.senderUsername = senderUsername;
        this.recipientUsername = recipientUsername;
        this.sharedAt = sharedAt;
        this.expiresAt = expiresAt;
        this.expired = expired;
        this.revoked = revoked;
        this.permission = permission;
        this.maxDownloads = maxDownloads;
        this.downloadCount = downloadCount;
    }

    public Long getShareId() { return shareId; }
    public Long getFileId() { return fileId; }
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
    public Long getFileSize() { return fileSize; }
    public String getSenderUsername() { return senderUsername; }
    public String getRecipientUsername() { return recipientUsername; }
    public Instant getSharedAt() { return sharedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isExpired() { return expired; }
    public boolean isRevoked() { return revoked; }
    public String getPermission() { return permission; }
    public Integer getMaxDownloads() { return maxDownloads; }
    public int getDownloadCount() { return downloadCount; }
}
