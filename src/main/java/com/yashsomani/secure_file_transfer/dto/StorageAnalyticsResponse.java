package com.yashsomani.secure_file_transfer.dto;

import java.util.List;
import java.util.Map;

public class StorageAnalyticsResponse {

    private long usedStorageBytes;
    private long totalQuotaBytes;
    private long availableStorageBytes;
    private double usagePercentage;
    private long encryptedFilesCount;
    private long activeSharedByMeCount;
    private long activeSharedWithMeCount;
    private long sharedFilesCount;
    private long totalDownloads;
    private long trashFilesCount;
    private List<StorageCategoryBreakdown> breakdown;
    private List<FileMetadataResponse> topDownloadedFiles;
    private List<FileMetadataResponse> recentFiles;
    private List<Map<String, Object>> dailyTrends;
    private List<SecurityLogResponse> recentActivity;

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
        this(usedStorageBytes, totalQuotaBytes, availableStorageBytes, usagePercentage,
                encryptedFilesCount, activeSharedByMeCount, activeSharedWithMeCount,
                sharedFilesCount, 0L, 0L, breakdown, List.of(), List.of(), List.of(), List.of());
    }

    public StorageAnalyticsResponse(
            long usedStorageBytes,
            long totalQuotaBytes,
            long availableStorageBytes,
            double usagePercentage,
            long encryptedFilesCount,
            long activeSharedByMeCount,
            long activeSharedWithMeCount,
            long sharedFilesCount,
            long totalDownloads,
            long trashFilesCount,
            List<StorageCategoryBreakdown> breakdown,
            List<FileMetadataResponse> topDownloadedFiles,
            List<FileMetadataResponse> recentFiles,
            List<Map<String, Object>> dailyTrends,
            List<SecurityLogResponse> recentActivity) {
        this.usedStorageBytes = usedStorageBytes;
        this.totalQuotaBytes = totalQuotaBytes;
        this.availableStorageBytes = availableStorageBytes;
        this.usagePercentage = usagePercentage;
        this.encryptedFilesCount = encryptedFilesCount;
        this.activeSharedByMeCount = activeSharedByMeCount;
        this.activeSharedWithMeCount = activeSharedWithMeCount;
        this.sharedFilesCount = sharedFilesCount;
        this.totalDownloads = totalDownloads;
        this.trashFilesCount = trashFilesCount;
        this.breakdown = breakdown;
        this.topDownloadedFiles = topDownloadedFiles;
        this.recentFiles = recentFiles;
        this.dailyTrends = dailyTrends;
        this.recentActivity = recentActivity;
    }

    public long getUsedStorageBytes() { return usedStorageBytes; }
    public long getTotalQuotaBytes() { return totalQuotaBytes; }
    public long getAvailableStorageBytes() { return availableStorageBytes; }
    public double getUsagePercentage() { return usagePercentage; }
    public long getEncryptedFilesCount() { return encryptedFilesCount; }
    public long getActiveSharedByMeCount() { return activeSharedByMeCount; }
    public long getActiveSharedWithMeCount() { return activeSharedWithMeCount; }
    public long getSharedFilesCount() { return sharedFilesCount; }
    public long getTotalDownloads() { return totalDownloads; }
    public long getTrashFilesCount() { return trashFilesCount; }
    public List<StorageCategoryBreakdown> getBreakdown() { return breakdown; }
    public List<FileMetadataResponse> getTopDownloadedFiles() { return topDownloadedFiles; }
    public List<FileMetadataResponse> getRecentFiles() { return recentFiles; }
    public List<Map<String, Object>> getDailyTrends() { return dailyTrends; }
    public List<SecurityLogResponse> getRecentActivity() { return recentActivity; }
}
