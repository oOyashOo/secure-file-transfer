package com.yashsomani.secure_file_transfer.entity;

import com.yashsomani.secure_file_transfer.FileMetadata;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "file_versions",
    indexes = {
        @Index(name = "idx_file_version_file", columnList = "file_id, versionNumber")
    }
)
public class FileVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "file_id", nullable = false)
    private FileMetadata file;

    @Column(nullable = false)
    private int versionNumber;

    @Column(nullable = false)
    private String encryptedFilename;

    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private Long fileSize;

    @Column(length = 64)
    private String sha256Hash;

    @Column(nullable = false)
    private String keyVersion;

    @Column(length = 512)
    private String wrappedDataKey;

    @Column(length = 50)
    private String encryptionScheme;

    @Column(nullable = false)
    private LocalDateTime archivedAt;

    public FileVersion() {
    }

    public FileVersion(FileMetadata source) {
        this.file = source;
        this.versionNumber = source.getVersionNumber();
        this.encryptedFilename = source.getEncryptedFilename();
        this.contentType = source.getContentType();
        this.fileSize = source.getFileSize();
        this.sha256Hash = source.getSha256Hash();
        this.keyVersion = source.getKeyVersion();
        this.wrappedDataKey = source.getWrappedDataKey();
        this.encryptionScheme = source.getEncryptionScheme();
        this.archivedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public FileMetadata getFile() {
        return file;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public String getEncryptedFilename() {
        return encryptedFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public String getKeyVersion() {
        return keyVersion;
    }

    public String getWrappedDataKey() {
        return wrappedDataKey;
    }

    public String getEncryptionScheme() {
        return encryptionScheme;
    }

    public LocalDateTime getArchivedAt() {
        return archivedAt;
    }
}
