package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class KeyManagementService {

    private final FileEncryptionService encryptionService;
    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final SecurityLogService securityLogService;

    public KeyManagementService(
            FileEncryptionService encryptionService,
            FileRepository fileRepository,
            UserRepository userRepository,
            SecurityLogService securityLogService) {
        this.encryptionService = encryptionService;
        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.securityLogService = securityLogService;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public Map<String, Object> getKeyStatus(String email) throws Exception {
        User owner = getUser(email);
        List<FileMetadata> files = fileRepository.findByOwnerOrderByUploadedAtDesc(owner);

        long envelopeCount = 0;
        long legacyCount = 0;
        Map<String, Long> byVersion = new LinkedHashMap<>();

        for (FileMetadata f : files) {
            String ver = f.getKeyVersion();
            byVersion.merge(ver, 1L, Long::sum);
            if (f.getWrappedDataKey() != null && !f.getWrappedDataKey().isBlank()) {
                envelopeCount++;
            } else {
                legacyCount++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activeKekVersion", encryptionService.getActiveKekVersion());
        result.put("envelopeEncryptedFiles", envelopeCount);
        result.put("legacyEncryptedFiles", legacyCount);
        result.put("filesByKeyVersion", byVersion);
        return result;
    }

    /**
     * Rotates the active KEK to a fresh version and re-wraps all envelope-encrypted DEKs
     * owned by the user without re-encrypting file payloads on disk.
     */
    @Transactional
    @PreAuthorize("authentication.name == #email")
    public Map<String, Object> rotateUserKeys(String email) throws Exception {
        User owner = getUser(email);
        String newKekVersion = encryptionService.createNextKekVersion();

        List<FileMetadata> files = fileRepository.findByOwnerOrderByUploadedAtDesc(owner);
        int rotatedCount = 0;

        for (FileMetadata file : files) {
            if (file.getWrappedDataKey() != null && !file.getWrappedDataKey().isBlank()
                    && !newKekVersion.equals(file.getKeyVersion())) {
                String rewrapped = encryptionService.rewrapDataKey(
                        file.getKeyVersion(),
                        file.getWrappedDataKey(),
                        newKekVersion
                );
                file.setWrappedDataKey(rewrapped);
                file.setKeyVersion(newKekVersion);
                fileRepository.save(file);
                rotatedCount++;
            }
        }

        securityLogService.logActivity(
                email,
                "KEY_ROTATION",
                "Rotated KEK to " + newKekVersion + " (" + rotatedCount + " file DEK(s) re-wrapped)",
                "SUCCESS"
        );

        return Map.of(
                "newKekVersion", newKekVersion,
                "rotatedFilesCount", rotatedCount,
                "message", "Key rotation completed cleanly."
        );
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
    }
}
