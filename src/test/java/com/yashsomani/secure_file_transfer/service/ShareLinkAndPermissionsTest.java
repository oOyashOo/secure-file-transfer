package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FileShareResponse;
import com.yashsomani.secure_file_transfer.dto.ShareLinkResponse;
import com.yashsomani.secure_file_transfer.exception.ShareExpiredException;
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

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ShareLinkAndPermissionsTest {

    @Autowired private FileShareService fileShareService;
    @Autowired private ShareLinkService shareLinkService;
    @Autowired private FriendService friendService;
    @Autowired private UserRepository userRepository;
    @Autowired private FileRepository fileRepository;

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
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
        file.setOriginalFilename("plan.pdf");
        file.setEncryptedFilename(UUID.randomUUID() + "_plan.pdf.enc");
        file.setContentType("application/pdf");
        file.setFileSize(512L);
        file.setKeyVersion("kek-v3");
        file.setOwner(owner);
        return fileRepository.save(file);
    }

    private void auth(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        email, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    @Test
    void viewOnlyOneTimeAndFriendsOnlySharePermissionsEnforced() {
        User owner = createUser("sl_owner");
        User recipient = createUser("sl_recip");
        FileMetadata file = createFile(owner);

        // friendsOnly = true rejects non-friend
        auth(owner.getEmail());
        assertThrows(IllegalArgumentException.class, () ->
                fileShareService.shareFile(
                        file.getId(), recipient.getEmail(), owner.getEmail(),
                        "24H", null, "DOWNLOAD", 1, true));

        // Become friends
        var req = friendService.sendRequest(owner.getEmail(), recipient.getEmail());
        auth(recipient.getEmail());
        friendService.acceptRequest(req.getId(), recipient.getEmail());

        // Share VIEW_ONLY
        auth(owner.getEmail());
        FileShareResponse viewShare = fileShareService.shareFile(
                file.getId(), recipient.getEmail(), owner.getEmail(),
                "24H", null, "VIEW_ONLY", null, true);

        auth(recipient.getEmail());
        assertNotNull(fileShareService.getSharedFile(viewShare.getShareId(), recipient.getEmail(), true));
        assertThrows(SecurityException.class, () ->
                fileShareService.getSharedFileForDownload(viewShare.getShareId(), recipient.getEmail()));

        // Revoke & share one-time DOWNLOAD
        auth(owner.getEmail());
        fileShareService.revokeShare(viewShare.getShareId(), owner.getEmail());
        FileShareResponse oneTime = fileShareService.shareFile(
                file.getId(), recipient.getEmail(), owner.getEmail(),
                "24H", null, "DOWNLOAD", 1, true);

        auth(recipient.getEmail());
        assertNotNull(fileShareService.getSharedFileForDownload(oneTime.getShareId(), recipient.getEmail()));
        assertThrows(ShareExpiredException.class, () ->
                fileShareService.getSharedFileForDownload(oneTime.getShareId(), recipient.getEmail()));
    }

    @Test
    void shareLinkGeneratesQrEnforcesPasswordLimitAndRevocation() {
        User owner = createUser("lnk_owner");
        FileMetadata file = createFile(owner);

        auth(owner.getEmail());
        ShareLinkResponse created = shareLinkService.createShareLink(
                file.getId(),
                owner.getEmail(),
                "24H",
                null,
                "DOWNLOAD",
                1,
                "SecretLink!9",
                "http://localhost:8080"
        );

        assertNotNull(created.getShareUrl());
        assertTrue(created.getShareUrl().contains("?token="));
        assertTrue(created.getQrSvg().contains("<svg "));
        assertTrue(created.isPasswordProtected());

        String token = created.getShareUrl().substring(created.getShareUrl().indexOf("?token=") + 7);
        assertEquals("plan.pdf", shareLinkService.getPublicLinkInfo(token).get("fileName"));

        // Wrong password rejected
        assertThrows(SecurityException.class, () ->
                shareLinkService.authorizePublicAccess(token, "wrong", true));

        // Correct password succeeds once, then hits maxDownloads=1 limit
        assertNotNull(shareLinkService.authorizePublicAccess(token, "SecretLink!9", true));
        assertThrows(ShareExpiredException.class, () ->
                shareLinkService.authorizePublicAccess(token, "SecretLink!9", true));

        // Revocation works on another link
        ShareLinkResponse second = shareLinkService.createShareLink(
                file.getId(), owner.getEmail(), "NONE", null, "VIEW_ONLY", null, null, "http://localhost:8080");
        String token2 = second.getShareUrl().substring(second.getShareUrl().indexOf("?token=") + 7);
        assertThrows(SecurityException.class, () ->
                shareLinkService.authorizePublicAccess(token2, null, true));
        assertNotNull(shareLinkService.authorizePublicAccess(token2, null, false));
        shareLinkService.revokeShareLink(second.getId(), owner.getEmail());
        assertThrows(ShareExpiredException.class, () ->
                shareLinkService.getPublicLinkInfo(token2));
    }
}
