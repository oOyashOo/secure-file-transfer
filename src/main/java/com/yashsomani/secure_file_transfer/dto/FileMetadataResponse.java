package com.yashsomani.secure_file_transfer.dto;

import com.yashsomani.secure_file_transfer.FileMetadata;

import java.time.LocalDateTime;

public class FileMetadataResponse {

    private Long id;
    private String originalFilename;
    private String contentType;
    private Long fileSize;
    private String sha256Hash;
    private String keyVersion;
    private String encryptionScheme;
    private Long folderId;
    private String folderName;
    private int versionNumber;
    private long downloadCount;
    private boolean deleted;
    private LocalDateTime deletedAt;
    private LocalDateTime uploadedAt;

    public FileMetadataResponse(
            Long id,
            String originalFilename,
            String contentType,
            Long fileSize,
            String sha256Hash,
            String keyVersion,
            String encryptionScheme,
            Long folderId,
            String folderName,
            int versionNumber,
            long downloadCount,
            boolean deleted,
            LocalDateTime deletedAt,
            LocalDateTime uploadedAt) {
        this.id = id;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.sha256Hash = sha256Hash;
        this.keyVersion = keyVersion;
        this.encryptionScheme = encryptionScheme;
        this.folderId = folderId;
        this.folderName = folderName;
        this.versionNumber = versionNumber;
        this.downloadCount = downloadCount;
        this.deleted = deleted;
        this.deletedAt = deletedAt;
        this.uploadedAt = uploadedAt;
    }

    public static FileMetadataResponse from(FileMetadata file) {
        return new FileMetadataResponse(
                file.getId(),
                file.getOriginalFilename(),
                file.getContentType(),
                file.getFileSize(),
                file.getSha256Hash(),
                file.getKeyVersion(),
                file.getEncryptionScheme(),
                file.getFolder() != null ? file.getFolder().getId() : null,
                file.getFolder() != null ? file.getFolder().getName() : null,
                file.getVersionNumber(),
                file.getDownloadCount(),
                file.isDeleted(),
                file.getDeletedAt(),
                file.getUploadedAt()
        );
    }

    public Long getId() { return id; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public Long getFileSize() { return fileSize; }
    public String getSha256Hash() { return sha256Hash; }
    public String getKeyVersion() { return keyVersion; }
    public String getEncryptionScheme() { return encryptionScheme; }
    public Long getFolderId() { return folderId; }
    public String getFolderName() { return folderName; }
    public int getVersionNumber() { return versionNumber; }
    public long getDownloadCount() { return downloadCount; }
    public boolean isDeleted() { return deleted; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }
}
