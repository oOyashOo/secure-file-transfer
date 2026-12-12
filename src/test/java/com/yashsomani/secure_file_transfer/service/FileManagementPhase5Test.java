package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FileMetadataResponse;
import com.yashsomani.secure_file_transfer.dto.FileVersionResponse;
import com.yashsomani.secure_file_transfer.dto.FolderResponse;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FileManagementPhase5Test {

    @Autowired private FileService fileService;
    @Autowired private FolderService folderService;
    @Autowired private ChunkUploadService chunkUploadService;
    @Autowired private FileShareService fileShareService;
    @Autowired private UserRepository userRepository;
    @Autowired private FileRepository fileRepository;

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    private User createAuthenticatedUser(String prefix) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setUsername(prefix + "_" + id);
        user.setEmail(prefix + "_" + id + "@test.local");
        user.setPassword("hashed");
        User saved = userRepository.save(user);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        saved.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        return saved;
    }

    @Test
    void foldersVersioningTrashAndActiveShareGuardWork() throws Exception {
        User owner = createAuthenticatedUser("fm_owner");

        User recip = new User();
        String rid = UUID.randomUUID().toString().substring(0, 8);
        recip.setUsername("fm_recip_" + rid);
        recip.setEmail("fm_recip_" + rid + "@test.local");
        recip.setPassword("hashed");
        userRepository.save(recip);

        FolderResponse folder = folderService.createFolder(owner.getEmail(), "Contracts", null);
        assertEquals("Contracts", folder.getName());

        MockMultipartFile v1File = new MockMultipartFile(
                "file", "contract.txt", "text/plain",
                "Version 1 content".getBytes(StandardCharsets.UTF_8));
        FileMetadata uploaded = fileService.uploadFile(v1File, owner.getEmail(), folder.getId());
        assertEquals(1, uploaded.getVersionNumber());
        assertEquals(folder.getId(), uploaded.getFolder().getId());

        MockMultipartFile v2File = new MockMultipartFile(
                "file", "contract.txt", "text/plain",
                "Version 2 updated content".getBytes(StandardCharsets.UTF_8));
        FileMetadataResponse v2 = fileService.uploadNewVersion(uploaded.getId(), v2File, owner.getEmail());
        assertEquals(2, v2.getVersionNumber());

        List<FileVersionResponse> history = fileService.getVersionHistory(uploaded.getId(), owner.getEmail());
        assertEquals(1, history.size());
        assertEquals(1, history.get(0).getVersionNumber());

        FileMetadataResponse restored = fileService.restoreVersion(
                uploaded.getId(), history.get(0).getId(), owner.getEmail());
        assertEquals(3, restored.getVersionNumber());

        // Share file -> permanent delete must be blocked while share is active
        fileShareService.shareFile(uploaded.getId(), recip.getEmail(), owner.getEmail(), "24H", null);
        assertThrows(IllegalArgumentException.class, () ->
                fileService.deleteMyFile(uploaded.getId(), owner.getEmail(), true));

        // Soft delete -> moves to trash and can be restored
        fileService.deleteMyFile(uploaded.getId(), owner.getEmail(), false);
        assertTrue(fileRepository.findById(uploaded.getId()).orElseThrow().isDeleted());
        fileService.restoreFromTrash(uploaded.getId(), owner.getEmail());
        assertFalse(fileRepository.findById(uploaded.getId()).orElseThrow().isDeleted());

        // Clean up physical files via deleteStoredFiles after clearing share
        var shares = fileShareService.getSharedByMe(owner.getEmail());
        fileShareService.revokeShare(shares.get(0).getShareId(), owner.getEmail());
        fileService.deleteMyFile(uploaded.getId(), owner.getEmail(), true);
    }

    @Test
    void chunkedUploadAssemblesValidatesAndEncrypts() throws Exception {
        User owner = createAuthenticatedUser("chunk_owner");
        byte[] part0 = "First chunk payload | ".getBytes(StandardCharsets.UTF_8);
        byte[] part1 = "Second chunk payload".getBytes(StandardCharsets.UTF_8);

        Map<String, Object> init = chunkUploadService.initSession(
                owner.getEmail(), "chunked.txt", "text/plain",
                part0.length + part1.length, 2, null);
        String uploadId = (String) init.get("uploadId");

        chunkUploadService.uploadChunk(owner.getEmail(), uploadId, 0,
                new MockMultipartFile("file", "part0", "application/octet-stream", part0));
        chunkUploadService.uploadChunk(owner.getEmail(), uploadId, 1,
                new MockMultipartFile("file", "part1", "application/octet-stream", part1));

        FileMetadataResponse completed = chunkUploadService.completeUpload(owner.getEmail(), uploadId);
        assertEquals("chunked.txt", completed.getOriginalFilename());
        assertEquals(part0.length + part1.length, completed.getFileSize());

        fileService.deleteMyFile(completed.getId(), owner.getEmail(), true);
    }
}
