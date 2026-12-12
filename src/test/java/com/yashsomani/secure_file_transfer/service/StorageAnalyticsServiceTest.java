package com.yashsomani.secure_file_transfer.service;

import static org.junit.jupiter.api.Assertions.*;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.StorageAnalyticsResponse;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@SpringBootTest
@Transactional
class StorageAnalyticsServiceTest {

    @Autowired
    private StorageAnalyticsService storageAnalyticsService;

    @Autowired
    private FileShareService fileShareService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FileRepository fileRepository;

    private User createUser(String prefix) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setUsername(prefix + "_" + id);
        user.setEmail(prefix + "_" + id + "@test.local");
        user.setPassword("hashed");
        return userRepository.save(user);
    }

    private FileMetadata createFile(User owner, String filename, String contentType, long size) {
        FileMetadata file = new FileMetadata();
        file.setOriginalFilename(filename);
        file.setEncryptedFilename(UUID.randomUUID() + "_" + filename + ".enc");
        file.setContentType(contentType);
        file.setFileSize(size);
        file.setKeyVersion("v2");
        file.setOwner(owner);
        return fileRepository.save(file);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldCalculateStorageMetricsAndCategoryBreakdown() {
        User owner = createUser("analytics_owner");
        User recipient = createUser("analytics_recip");

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        owner.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));

        FileMetadata img = createFile(owner, "photo.png", "image/png", 2048L);
        FileMetadata pdf = createFile(owner, "report.pdf", "application/pdf", 4096L);
        createFile(owner, "notes.txt", "text/plain", 1024L);

        fileShareService.shareFile(img.getId(), recipient.getEmail(), owner.getEmail(), "24H", null);
        fileShareService.shareFile(pdf.getId(), recipient.getEmail(), owner.getEmail(), "NONE", null);

        StorageAnalyticsResponse analytics = storageAnalyticsService.getStorageAnalytics(owner.getEmail());

        assertEquals(7168L, analytics.getUsedStorageBytes());
        assertEquals(analytics.getTotalQuotaBytes() - 7168L, analytics.getAvailableStorageBytes());
        assertEquals(3L, analytics.getEncryptedFilesCount());
        assertEquals(2L, analytics.getActiveSharedByMeCount());
        assertEquals(2L, analytics.getSharedFilesCount());
        assertEquals(0L, analytics.getActiveSharedWithMeCount());
        assertEquals(4, analytics.getBreakdown().size());

        var imagesBucket = analytics.getBreakdown().stream()
                .filter(b -> "Images".equals(b.getCategory()))
                .findFirst().orElseThrow();
        assertEquals(1L, imagesBucket.getFileCount());
        assertEquals(2048L, imagesBucket.getTotalBytes());
    }
}
