package com.yashsomani.secure_file_transfer.dto;

import com.yashsomani.secure_file_transfer.entity.FileVersion;

import java.time.LocalDateTime;

public class FileVersionResponse {

    private Long id;
    private int versionNumber;
    private String contentType;
    private Long fileSize;
    private String sha256Hash;
    private String keyVersion;
    private String encryptionScheme;
    private LocalDateTime archivedAt;

    public FileVersionResponse(
            Long id,
            int versionNumber,
            String contentType,
            Long fileSize,
            String sha256Hash,
            String keyVersion,
            String encryptionScheme,
            LocalDateTime archivedAt) {
        this.id = id;
        this.versionNumber = versionNumber;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.sha256Hash = sha256Hash;
        this.keyVersion = keyVersion;
        this.encryptionScheme = encryptionScheme;
        this.archivedAt = archivedAt;
    }

    public static FileVersionResponse from(FileVersion v) {
        return new FileVersionResponse(
                v.getId(),
                v.getVersionNumber(),
                v.getContentType(),
                v.getFileSize(),
                v.getSha256Hash(),
                v.getKeyVersion(),
                v.getEncryptionScheme(),
                v.getArchivedAt()
        );
    }

    public Long getId() { return id; }
    public int getVersionNumber() { return versionNumber; }
    public String getContentType() { return contentType; }
    public Long getFileSize() { return fileSize; }
    public String getSha256Hash() { return sha256Hash; }
    public String getKeyVersion() { return keyVersion; }
    public String getEncryptionScheme() { return encryptionScheme; }
    public LocalDateTime getArchivedAt() { return archivedAt; }
}
