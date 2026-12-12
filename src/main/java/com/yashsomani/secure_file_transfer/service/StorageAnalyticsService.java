package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.StorageAnalyticsResponse;
import com.yashsomani.secure_file_transfer.dto.StorageCategoryBreakdown;
import com.yashsomani.secure_file_transfer.entity.FileShare;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FileShareRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final long quotaBytes;

    public StorageAnalyticsService(
            UserRepository userRepository,
            FileRepository fileRepository,
            FileShareRepository fileShareRepository,
            @Value("${app.storage.quota-bytes:1073741824}") long quotaBytes) {
        this.userRepository = userRepository;
        this.fileRepository = fileRepository;
        this.fileShareRepository = fileShareRepository;
        this.quotaBytes = quotaBytes;
    }

    @Transactional(readOnly = true)
    public StorageAnalyticsResponse getStorageAnalytics(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        List<FileMetadata> ownedFiles = fileRepository.findByOwnerOrderByUploadedAtDesc(user);

        Map<String, long[]> buckets = new LinkedHashMap<>();
        buckets.put("Images", new long[2]);
        buckets.put("Documents & PDF", new long[2]);
        buckets.put("Text & Code", new long[2]);
        buckets.put("Other", new long[2]);

        long usedBytes = 0L;
        for (FileMetadata file : ownedFiles) {
            long size = file.getFileSize() != null ? file.getFileSize() : 0L;
            usedBytes += size;

            String category = classifyFile(file.getContentType(), file.getOriginalFilename());
            long[] stats = buckets.get(category);
            stats[0] += 1;
            stats[1] += size;
        }

        List<FileShare> sentShares = fileShareRepository.findBySenderAndRevokedFalseOrderBySharedAtDesc(user)
                .stream()
                .filter(share -> !share.isExpired())
                .toList();

        long activeSharedByMe = sentShares.size();
        long distinctSharedOwnedFiles = sentShares.stream()
                .map(share -> share.getFile().getId())
                .distinct()
                .count();

        long activeSharedWithMe = fileShareRepository.findByRecipientAndRevokedFalseOrderBySharedAtDesc(user)
                .stream()
                .filter(share -> !share.isExpired())
                .count();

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

        return new StorageAnalyticsResponse(
                usedBytes,
                quotaBytes,
                availableBytes,
                usagePercentage,
                ownedFiles.size(),
                activeSharedByMe,
                activeSharedWithMe,
                distinctSharedOwnedFiles,
                breakdown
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
