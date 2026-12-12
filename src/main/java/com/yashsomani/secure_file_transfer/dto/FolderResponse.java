package com.yashsomani.secure_file_transfer.dto;

import com.yashsomani.secure_file_transfer.entity.Folder;

import java.time.LocalDateTime;

public class FolderResponse {

    private Long id;
    private String name;
    private Long parentId;
    private String parentName;
    private LocalDateTime createdAt;

    public FolderResponse(Long id, String name, Long parentId, String parentName, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.parentId = parentId;
        this.parentName = parentName;
        this.createdAt = createdAt;
    }

    public static FolderResponse from(Folder folder) {
        return new FolderResponse(
                folder.getId(),
                folder.getName(),
                folder.getParent() != null ? folder.getParent().getId() : null,
                folder.getParent() != null ? folder.getParent().getName() : null,
                folder.getCreatedAt()
        );
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public Long getParentId() { return parentId; }
    public String getParentName() { return parentName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
