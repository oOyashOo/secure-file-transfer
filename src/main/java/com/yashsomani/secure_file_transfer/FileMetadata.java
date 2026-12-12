package com.yashsomani.secure_file_transfer;

import com.yashsomani.secure_file_transfer.entity.Folder;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "file_metadata",
    indexes = {
        @Index(name = "idx_file_owner_uploaded", columnList = "owner_id, uploadedAt"),
        @Index(name = "idx_file_owner_deleted", columnList = "owner_id, deleted")
    }
)
public class FileMetadata {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String originalFilename;

    @Column(nullable = false, unique = true)
    private String encryptedFilename;

    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private Long fileSize;

    @Column(length = 64)
    private String sha256Hash;

    @Column(nullable = false)
    private String keyVersion = "v1";

    @Column(length = 512)
    private String wrappedDataKey;

    @Column(length = 50, nullable = false, columnDefinition = "varchar(50) default 'LEGACY_AES256_GCM'")
    private String encryptionScheme = "LEGACY_AES256_GCM";

    @Column(nullable = false, columnDefinition = "bigint default 0")
    private long downloadCount = 0L;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean deleted = false;

    @Column
    private LocalDateTime deletedAt;

    @Column(nullable = false, columnDefinition = "int default 1")
    private int versionNumber = 1;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "folder_id")
    private Folder folder;

    public FileMetadata() {
    }

    @PrePersist
    public void onCreate() {
        uploadedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getEncryptedFilename() {
        return encryptedFilename;
    }

    public void setEncryptedFilename(String encryptedFilename) {
        this.encryptedFilename = encryptedFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public void setSha256Hash(String sha256Hash) {
        this.sha256Hash = sha256Hash;
    }

    public String getKeyVersion() {
        return keyVersion;
    }

    public void setKeyVersion(String keyVersion) {
        this.keyVersion = keyVersion;
    }

    public String getWrappedDataKey() {
        return wrappedDataKey;
    }

    public void setWrappedDataKey(String wrappedDataKey) {
        this.wrappedDataKey = wrappedDataKey;
    }

    public String getEncryptionScheme() {
        return encryptionScheme;
    }

    public void setEncryptionScheme(String encryptionScheme) {
        this.encryptionScheme = encryptionScheme;
    }

    public long getDownloadCount() {
        return downloadCount;
    }

    public void setDownloadCount(long downloadCount) {
        this.downloadCount = downloadCount;
    }

    public void incrementDownloadCount() {
        this.downloadCount++;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public void setVersionNumber(int versionNumber) {
        this.versionNumber = versionNumber;
    }

    public Folder getFolder() {
        return folder;
    }

    public void setFolder(Folder folder) {
        this.folder = folder;
    }
}