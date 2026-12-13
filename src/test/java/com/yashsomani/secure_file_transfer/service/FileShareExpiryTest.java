package com.yashsomani.secure_file_transfer.service;

import static org.junit.jupiter.api.Assertions.*;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FileShareResponse;
import com.yashsomani.secure_file_transfer.entity.FileShare;
import com.yashsomani.secure_file_transfer.exception.ShareExpiredException;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FileShareRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@SpringBootTest
@Transactional
class FileShareExpiryTest {

    @Autowired
    private FileShareService fileShareService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FileRepository fileRepository;

    @Autowired
    private FileShareRepository fileShareRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String email) {
        var auth = UsernamePasswordAuthenticationToken.authenticated(
                email, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private User createUser(String prefix) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setUsername(prefix + "_" + id);
        user.setEmail(prefix + "_" + id + "@test.local");
        user.setPassword("hashed");
        return userRepository.save(user);
    }

    private FileMetadata createFile(User owner) {
        FileMetadata file = new FileMetadata();
        file.setOriginalFilename("doc.txt");
        file.setEncryptedFilename(UUID.randomUUID() + "_doc.txt.enc");
        file.setContentType("text/plain");
        file.setFileSize(128L);
        file.setKeyVersion("v2");
        file.setOwner(owner);
        return fileRepository.save(file);
    }

    @Test
    void shouldSupportPresetsAndRejectPastCustomDate() {
        User sender = createUser("sender");
        User r1 = createUser("r1");
        User r2 = createUser("r2");
        User r3 = createUser("r3");
        FileMetadata file = createFile(sender);

        authenticateAs(sender.getEmail());

        FileShareResponse s1h = fileShareService.shareFile(
                file.getId(), r1.getEmail(), sender.getEmail(), "1H", null);
        assertNotNull(s1h.getExpiresAt());
        assertFalse(s1h.isExpired());

        FileShareResponse s24h = fileShareService.shareFile(
                file.getId(), r2.getEmail(), sender.getEmail(), "24H", null);
        assertTrue(s24h.getExpiresAt().isAfter(s1h.getExpiresAt()));

        FileShareResponse s7d = fileShareService.shareFile(
                file.getId(), r3.getEmail(), sender.getEmail(), "7D", null);
        assertTrue(s7d.getExpiresAt().isAfter(s24h.getExpiresAt()));

        User rNever = createUser("rnever");
        FileShareResponse sNever = fileShareService.shareFile(
                file.getId(), rNever.getEmail(), sender.getEmail(), "NEVER", null);
        assertNull(sNever.getExpiresAt());
        assertFalse(sNever.isExpired());

        User r4 = createUser("r4");
        assertThrows(IllegalArgumentException.class, () ->
                fileShareService.shareFile(
                        file.getId(),
                        r4.getEmail(),
                        sender.getEmail(),
                        "CUSTOM",
                        LocalDateTime.now().minusMinutes(10)));
    }

    @Test
    void shouldBlockAccessAndHideFromReceivedAfterExpiryAndAllowReshare() {
        User sender = createUser("sender2");
        User recipient = createUser("recip2");
        FileMetadata file = createFile(sender);

        authenticateAs(sender.getEmail());
        FileShareResponse created = fileShareService.shareFile(
                file.getId(),
                recipient.getEmail(),
                sender.getEmail(),
                "CUSTOM",
                LocalDateTime.now().plusHours(2));

        authenticateAs(recipient.getEmail());
        assertEquals(1, fileShareService.getSharedWithMe(recipient.getEmail()).size());

        // Simulate share expiration
        FileShare entity = fileShareRepository.findById(created.getShareId()).orElseThrow();
        entity.setExpiresAt(LocalDateTime.now().minusSeconds(5));
        fileShareRepository.saveAndFlush(entity);

        assertTrue(fileShareService.getSharedWithMe(recipient.getEmail()).isEmpty());
        assertThrows(ShareExpiredException.class, () ->
                fileShareService.getSharedFile(created.getShareId(), recipient.getEmail()));

        // Re-sharing after expiry should succeed
        authenticateAs(sender.getEmail());
        FileShareResponse reshared = fileShareService.shareFile(
                file.getId(),
                recipient.getEmail(),
                sender.getEmail(),
                "1H",
                null);
        assertNotEquals(created.getShareId(), reshared.getShareId());
        authenticateAs(recipient.getEmail());
        assertEquals(1, fileShareService.getSharedWithMe(recipient.getEmail()).size());
    }
}
