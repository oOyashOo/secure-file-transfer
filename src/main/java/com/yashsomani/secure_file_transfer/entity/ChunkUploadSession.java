package com.yashsomani.secure_file_transfer.entity;

import com.yashsomani.secure_file_transfer.User;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "chunk_upload_sessions",
    indexes = {
        @Index(name = "idx_chunk_upload_id", columnList = "uploadId", unique = true),
        @Index(name = "idx_chunk_expires", columnList = "expiresAt")
    }
)
public class ChunkUploadSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String uploadId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false)
    private String originalFilename;

    @Column(nullable = false)
    private String contentType;

    @Column(nullable = false)
    private long totalSize;

    @Column(nullable = false)
    private int totalChunks;

    @Column
    private Long folderId;

    @Column(nullable = false)
    private boolean completed = false;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    public ChunkUploadSession() {
    }

    public ChunkUploadSession(
            String uploadId,
            User owner,
            String originalFilename,
            String contentType,
            long totalSize,
            int totalChunks,
            Long folderId,
            LocalDateTime expiresAt) {
        this.uploadId = uploadId;
        this.owner = owner;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.totalSize = totalSize;
        this.totalChunks = totalChunks;
        this.folderId = folderId;
        this.completed = false;
        this.createdAt = LocalDateTime.now();
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public String getUploadId() {
        return uploadId;
    }

    public User getOwner() {
        return owner;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getTotalSize() {
        return totalSize;
    }

    public int getTotalChunks() {
        return totalChunks;
    }

    public Long getFolderId() {
        return folderId;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired() {
        return !expiresAt.isAfter(LocalDateTime.now());
    }
}
