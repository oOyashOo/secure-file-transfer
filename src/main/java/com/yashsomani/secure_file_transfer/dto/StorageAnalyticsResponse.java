package com.yashsomani.secure_file_transfer.dto;

import java.util.List;

public class StorageAnalyticsResponse {

    private long usedStorageBytes;
    private long totalQuotaBytes;
    private long availableStorageBytes;
    private double usagePercentage;
    private long encryptedFilesCount;
    private long activeSharedByMeCount;
    private long activeSharedWithMeCount;
    private long sharedFilesCount;
    private List<StorageCategoryBreakdown> breakdown;

    public StorageAnalyticsResponse(
            long usedStorageBytes,
            long totalQuotaBytes,
            long availableStorageBytes,
            double usagePercentage,
            long encryptedFilesCount,
            long activeSharedByMeCount,
            long activeSharedWithMeCount,
            long sharedFilesCount,
            List<StorageCategoryBreakdown> breakdown) {
        this.usedStorageBytes = usedStorageBytes;
        this.totalQuotaBytes = totalQuotaBytes;
        this.availableStorageBytes = availableStorageBytes;
        this.usagePercentage = usagePercentage;
        this.encryptedFilesCount = encryptedFilesCount;
        this.activeSharedByMeCount = activeSharedByMeCount;
        this.activeSharedWithMeCount = activeSharedWithMeCount;
        this.sharedFilesCount = sharedFilesCount;
        this.breakdown = breakdown;
    }

    public long getUsedStorageBytes() {
        return usedStorageBytes;
    }

    public long getTotalQuotaBytes() {
        return totalQuotaBytes;
    }

    public long getAvailableStorageBytes() {
        return availableStorageBytes;
    }

    public double getUsagePercentage() {
        return usagePercentage;
    }

    public long getEncryptedFilesCount() {
        return encryptedFilesCount;
    }

    public long getActiveSharedByMeCount() {
        return activeSharedByMeCount;
    }

    public long getActiveSharedWithMeCount() {
        return activeSharedWithMeCount;
    }

    public long getSharedFilesCount() {
        return sharedFilesCount;
    }

    public List<StorageCategoryBreakdown> getBreakdown() {
        return breakdown;
    }
}
