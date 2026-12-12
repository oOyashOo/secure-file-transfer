package com.yashsomani.secure_file_transfer.dto;

public class StorageCategoryBreakdown {

    private String category;
    private long fileCount;
    private long totalBytes;

    public StorageCategoryBreakdown(String category, long fileCount, long totalBytes) {
        this.category = category;
        this.fileCount = fileCount;
        this.totalBytes = totalBytes;
    }

    public String getCategory() {
        return category;
    }

    public long getFileCount() {
        return fileCount;
    }

    public long getTotalBytes() {
        return totalBytes;
    }
}
