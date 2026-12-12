package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.EncryptionResult;
import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FileMetadataResponse;
import com.yashsomani.secure_file_transfer.entity.ChunkUploadSession;
import com.yashsomani.secure_file_transfer.entity.Folder;
import com.yashsomani.secure_file_transfer.repository.ChunkUploadRepository;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FolderRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class ChunkUploadService {

    private final ChunkUploadRepository chunkUploadRepository;
    private final UserRepository userRepository;
    private final FileRepository fileRepository;
    private final FolderRepository folderRepository;
    private final FileValidationService validationService;
    private final MalwareScanService malwareScanService;
    private final FileEncryptionService encryptionService;
    private final SecurityLogService securityLogService;
    private final Path chunkBaseDir;
    private final int expiryHours;

    public ChunkUploadService(
            ChunkUploadRepository chunkUploadRepository,
            UserRepository userRepository,
            FileRepository fileRepository,
            FolderRepository folderRepository,
            FileValidationService validationService,
            MalwareScanService malwareScanService,
            FileEncryptionService encryptionService,
            SecurityLogService securityLogService,
            @Value("${app.upload.chunk-dir:chunk-uploads}") String chunkDir,
            @Value("${app.upload.chunk-expiry-hours:24}") int expiryHours) {
        this.chunkUploadRepository = chunkUploadRepository;
        this.userRepository = userRepository;
        this.fileRepository = fileRepository;
        this.folderRepository = folderRepository;
        this.validationService = validationService;
        this.malwareScanService = malwareScanService;
        this.encryptionService = encryptionService;
        this.securityLogService = securityLogService;
        this.chunkBaseDir = Paths.get(chunkDir).toAbsolutePath().normalize();
        this.expiryHours = Math.max(1, expiryHours);
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public Map<String, Object> initSession(
            String email,
            String filename,
            String contentType,
            long totalSize,
            int totalChunks,
            Long folderId) throws Exception {

        User owner = getUser(email);
        validationService.validateFilenameOnly(filename);

        if (totalSize <= 0 || totalSize > FileValidationService.MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Invalid file size for chunked upload.");
        }
        if (totalChunks <= 0 || totalChunks > 10_000) {
            throw new IllegalArgumentException("Invalid totalChunks count.");
        }
        if (folderId != null) {
            folderRepository.findByIdAndOwner(folderId, owner)
                    .orElseThrow(() -> new NoSuchElementException("Target folder not found."));
        }

        String uploadId = UUID.randomUUID().toString();
        Files.createDirectories(resolveSessionDir(uploadId));

        String safeFilename = Paths.get(filename.trim()).getFileName().toString();
        String safeType = (contentType != null && !contentType.isBlank())
                ? contentType
                : "application/octet-stream";

        ChunkUploadSession session = chunkUploadRepository.save(new ChunkUploadSession(
                uploadId,
                owner,
                safeFilename,
                safeType,
                totalSize,
                totalChunks,
                folderId,
                LocalDateTime.now().plusHours(expiryHours)
        ));

        return Map.of(
                "uploadId", session.getUploadId(),
                "totalChunks", session.getTotalChunks(),
                "expiresAt", session.getExpiresAt()
        );
    }

    @PreAuthorize("authentication.name == #email")
    public Map<String, Object> uploadChunk(
            String email,
            String uploadId,
            int chunkIndex,
            MultipartFile chunk) throws IOException {

        User owner = getUser(email);
        ChunkUploadSession session = getActiveSession(uploadId, owner);

        if (chunkIndex < 0 || chunkIndex >= session.getTotalChunks()) {
            throw new IllegalArgumentException("Invalid chunk index.");
        }
        if (chunk == null || chunk.isEmpty()) {
            throw new IllegalArgumentException("Chunk payload is empty.");
        }

        Path sessionDir = resolveSessionDir(uploadId);
        Files.createDirectories(sessionDir);
        Path chunkPath = sessionDir.resolve("part_" + chunkIndex).normalize();
        if (!chunkPath.startsWith(sessionDir)) {
            throw new IOException("Invalid chunk path.");
        }

        try (InputStream in = chunk.getInputStream()) {
            Files.copy(in, chunkPath, StandardCopyOption.REPLACE_EXISTING);
        }

        return Map.of(
                "uploadId", uploadId,
                "chunkIndex", chunkIndex,
                "uploadedChunks", listUploadedChunkIndices(sessionDir, session.getTotalChunks())
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public Map<String, Object> getSessionStatus(String email, String uploadId) throws IOException {
        User owner = getUser(email);
        ChunkUploadSession session = getActiveSession(uploadId, owner);
        Path sessionDir = resolveSessionDir(uploadId);
        List<Integer> uploaded = listUploadedChunkIndices(sessionDir, session.getTotalChunks());
        return Map.of(
                "uploadId", uploadId,
                "totalChunks", session.getTotalChunks(),
                "uploadedChunks", uploaded,
                "completed", session.isCompleted()
        );
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public FileMetadataResponse completeUpload(String email, String uploadId) throws Exception {
        User owner = getUser(email);
        ChunkUploadSession session = getActiveSession(uploadId, owner);
        Path sessionDir = resolveSessionDir(uploadId);

        for (int i = 0; i < session.getTotalChunks(); i++) {
            if (!Files.isRegularFile(sessionDir.resolve("part_" + i))) {
                throw new IllegalArgumentException("Missing chunk " + i + " of " + session.getTotalChunks());
            }
        }

        Path assembledTemp = Files.createTempFile(sessionDir, "assembled-", ".tmp");
        try {
            long assembledBytes = 0L;
            try (OutputStream out = Files.newOutputStream(assembledTemp)) {
                byte[] buffer = new byte[8192];
                for (int i = 0; i < session.getTotalChunks(); i++) {
                    Path partPath = sessionDir.resolve("part_" + i);
                    try (InputStream in = Files.newInputStream(partPath)) {
                        int read;
                        while ((read = in.read(buffer)) != -1) {
                            out.write(buffer, 0, read);
                            assembledBytes += read;
                        }
                    }
                }
            }

            validationService.validateAssembledFile(assembledTemp, session.getOriginalFilename());
            malwareScanService.scanFile(assembledTemp);

            String sha256 = encryptionService.calculateSha256(assembledTemp);
            EncryptionResult encResult = encryptionService.encryptFile(assembledTemp, session.getOriginalFilename());

            Folder folder = null;
            if (session.getFolderId() != null) {
                folder = folderRepository.findByIdAndOwner(session.getFolderId(), owner).orElse(null);
            }

            FileMetadata metadata = new FileMetadata();
            metadata.setOriginalFilename(session.getOriginalFilename());
            metadata.setEncryptedFilename(encResult.encryptedFilename());
            metadata.setContentType(session.getContentType());
            metadata.setFileSize(assembledBytes);
            metadata.setSha256Hash(sha256);
            metadata.setKeyVersion(encResult.keyVersion());
            metadata.setWrappedDataKey(encResult.wrappedDataKey());
            metadata.setEncryptionScheme(encResult.encryptionScheme());
            metadata.setOwner(owner);
            metadata.setFolder(folder);

            FileMetadata saved = fileRepository.save(metadata);
            session.setCompleted(true);
            chunkUploadRepository.save(session);

            securityLogService.logActivity(
                    owner.getEmail(),
                    "FILE_UPLOAD",
                    "Completed chunked upload & encryption for \"" + saved.getOriginalFilename()
                            + "\" (" + saved.getFileSize() + " bytes)",
                    "SUCCESS"
            );

            return FileMetadataResponse.from(saved);
        } finally {
            Files.deleteIfExists(assembledTemp);
            deleteDirectoryQuietly(sessionDir);
        }
    }

    @Transactional
    public long cleanupAbandonedSessions() {
        List<ChunkUploadSession> expired =
                chunkUploadRepository.findByExpiresAtBeforeOrCompletedTrue(LocalDateTime.now());
        long cleaned = 0L;
        for (ChunkUploadSession session : expired) {
            deleteDirectoryQuietly(resolveSessionDir(session.getUploadId()));
            chunkUploadRepository.delete(session);
            cleaned++;
        }
        return cleaned;
    }

    private ChunkUploadSession getActiveSession(String uploadId, User owner) {
        ChunkUploadSession session = chunkUploadRepository.findByUploadIdAndOwner(uploadId, owner)
                .orElseThrow(() -> new NoSuchElementException("Upload session not found."));
        if (session.isCompleted()) {
            throw new IllegalArgumentException("Upload session already completed.");
        }
        if (session.isExpired()) {
            throw new IllegalArgumentException("Upload session has expired.");
        }
        return session;
    }

    private List<Integer> listUploadedChunkIndices(Path sessionDir, int totalChunks) {
        List<Integer> indices = new ArrayList<>();
        if (!Files.exists(sessionDir)) {
            return indices;
        }
        for (int i = 0; i < totalChunks; i++) {
            if (Files.isRegularFile(sessionDir.resolve("part_" + i))) {
                indices.add(i);
            }
        }
        return indices;
    }

    private Path resolveSessionDir(String uploadId) {
        String safeId = Paths.get(uploadId).getFileName().toString();
        Path dir = chunkBaseDir.resolve(safeId).normalize();
        if (!dir.startsWith(chunkBaseDir)) {
            throw new IllegalArgumentException("Invalid upload ID.");
        }
        return dir;
    }

    private void deleteDirectoryQuietly(Path dir) {
        try {
            if (Files.exists(dir)) {
                try (var stream = Files.walk(dir)) {
                    stream.sorted(java.util.Comparator.reverseOrder())
                            .forEach(p -> {
                                try {
                                    Files.deleteIfExists(p);
                                } catch (IOException ignored) {
                                }
                            });
                }
            }
        } catch (IOException ignored) {
        }
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
    }
}
