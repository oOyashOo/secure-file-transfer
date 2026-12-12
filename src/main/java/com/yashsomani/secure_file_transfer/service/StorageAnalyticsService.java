package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FileMetadataResponse;
import com.yashsomani.secure_file_transfer.dto.SecurityLogResponse;
import com.yashsomani.secure_file_transfer.dto.StorageAnalyticsResponse;
import com.yashsomani.secure_file_transfer.dto.StorageCategoryBreakdown;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FileShareRepository;
import com.yashsomani.secure_file_transfer.repository.SecurityLogRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class StorageAnalyticsService {

    private static final Set<String> IMAGE_EXTS = Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg");
    private static final Set<String> DOC_EXTS = Set.of("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt");
    private static final Set<String> TEXT_EXTS = Set.of(
            "txt", "md", "json", "csv", "log", "xml", "yaml", "yml",
            "java", "py", "js", "ts", "css", "html", "sql", "properties", "sh", "bat");

    private final UserRepository userRepository;
    private final FileRepository fileRepository;
    private final FileShareRepository fileShareRepository;
    private final SecurityLogRepository securityLogRepository;
    private final long quotaBytes;

    public StorageAnalyticsService(
            UserRepository userRepository,
            FileRepository fileRepository,
            FileShareRepository fileShareRepository,
            SecurityLogRepository securityLogRepository,
            @Value("${app.storage.quota-bytes:1073741824}") long quotaBytes) {
        this.userRepository = userRepository;
        this.fileRepository = fileRepository;
        this.fileShareRepository = fileShareRepository;
        this.securityLogRepository = securityLogRepository;
        this.quotaBytes = quotaBytes;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public StorageAnalyticsResponse getStorageAnalytics(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        LocalDateTime now = LocalDateTime.now();
        long usedBytes = fileRepository.sumActiveStorageByOwner(user);
        long encryptedFilesCount = fileRepository.countActiveFilesByOwner(user);
        long totalDownloads = fileRepository.sumDownloadsByOwner(user);
        long trashFilesCount = fileRepository.countTrashFilesByOwner(user);

        long activeSharedByMe = fileShareRepository.countActiveSharesBySender(user, now);
        long distinctSharedOwnedFiles = fileShareRepository.countDistinctSharedFilesBySender(user, now);
        long activeSharedWithMe = fileShareRepository.countActiveSharesByRecipient(user, now);

        Map<String, long[]> buckets = new LinkedHashMap<>();
        buckets.put("Images", new long[2]);
        buckets.put("Documents & PDF", new long[2]);
        buckets.put("Text & Code", new long[2]);
        buckets.put("Other", new long[2]);

        // Use lightweight projection tuple instead of loading full entities
        List<Object[]> projections = fileRepository.findStorageProjectionByOwner(user);
        Map<LocalDate, Long> uploadCountsByDay = new LinkedHashMap<>();
        LocalDate startDay = LocalDate.now().minusDays(6);
        for (int i = 0; i < 7; i++) {
            uploadCountsByDay.put(startDay.plusDays(i), 0L);
        }

        for (Object[] row : projections) {
            String ct = (String) row[0];
            String filename = (String) row[1];
            long size = row[2] != null ? ((Number) row[2]).longValue() : 0L;
            LocalDateTime uploadedAt = (LocalDateTime) row[3];

            String category = classifyFile(ct, filename);
            long[] stats = buckets.get(category);
            stats[0] += 1;
            stats[1] += size;

            if (uploadedAt != null) {
                LocalDate day = uploadedAt.toLocalDate();
                if (uploadCountsByDay.containsKey(day)) {
                    uploadCountsByDay.put(day, uploadCountsByDay.get(day) + 1L);
                }
            }
        }

        Map<LocalDate, Long> downloadCountsByDay = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            downloadCountsByDay.put(startDay.plusDays(i), 0L);
        }
        List<LocalDateTime> downloadTimestamps = securityLogRepository.findTimestampsByActorAndActionSince(
                email, "FILE_DOWNLOAD", startDay.atStartOfDay());
        for (LocalDateTime ts : downloadTimestamps) {
            LocalDate day = ts.toLocalDate();
            if (downloadCountsByDay.containsKey(day)) {
                downloadCountsByDay.put(day, downloadCountsByDay.get(day) + 1L);
            }
        }

        List<Map<String, Object>> dailyTrends = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            LocalDate day = startDay.plusDays(i);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", day.toString());
            point.put("uploads", uploadCountsByDay.getOrDefault(day, 0L));
            point.put("downloads", downloadCountsByDay.getOrDefault(day, 0L));
            dailyTrends.add(point);
        }

        long availableBytes = Math.max(0L, quotaBytes - usedBytes);
        double usagePercentage = quotaBytes > 0
                ? Math.min(100.0, Math.round((usedBytes * 10000.0) / quotaBytes) / 100.0)
                : 0.0;

        List<StorageCategoryBreakdown> breakdown = buckets.entrySet().stream()
                .map(entry -> new StorageCategoryBreakdown(
                        entry.getKey(),
                        entry.getValue()[0],
                        entry.getValue()[1]
                ))
                .toList();

        List<FileMetadataResponse> topDownloaded = fileRepository
                .findTop5ByOwnerAndDeletedFalseOrderByDownloadCountDesc(user)
                .stream()
                .map(FileMetadataResponse::from)
                .toList();

        List<FileMetadataResponse> recentFiles = fileRepository
                .findTop5ByOwnerAndDeletedFalseOrderByUploadedAtDesc(user)
                .stream()
                .map(FileMetadataResponse::from)
                .toList();

        List<SecurityLogResponse> recentActivity = securityLogRepository
                .findTop8ByActorEmailIgnoreCaseOrderByCreatedAtDesc(email)
                .stream()
                .map(log -> new SecurityLogResponse(
                        log.getId(),
                        log.getAction(),
                        log.getDetails(),
                        log.getStatus(),
                        log.getIpAddress(),
                        log.getCreatedAt()
                ))
                .toList();

        return new StorageAnalyticsResponse(
                usedBytes,
                quotaBytes,
                availableBytes,
                usagePercentage,
                encryptedFilesCount,
                activeSharedByMe,
                activeSharedWithMe,
                distinctSharedOwnedFiles,
                totalDownloads,
                trashFilesCount,
                breakdown,
                topDownloaded,
                recentFiles,
                dailyTrends,
                recentActivity
        );
    }

    private String classifyFile(String contentType, String filename) {
        String ct = contentType == null ? "" : contentType.trim().toLowerCase(Locale.ROOT);
        String ext = "";
        if (filename != null) {
            int dot = filename.lastIndexOf('.');
            if (dot != -1 && dot < filename.length() - 1) {
                ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
            }
        }

        if (ct.startsWith("image/") || IMAGE_EXTS.contains(ext)) {
            return "Images";
        }
        if ("application/pdf".equals(ct) || ct.contains("document") || ct.contains("spreadsheet")
                || ct.contains("presentation") || DOC_EXTS.contains(ext)) {
            return "Documents & PDF";
        }
        if (ct.startsWith("text/") || "application/json".equals(ct) || "application/xml".equals(ct)
                || TEXT_EXTS.contains(ext)) {
            return "Text & Code";
        }
        return "Other";
    }
}
