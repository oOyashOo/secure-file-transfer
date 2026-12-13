package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.EncryptionResult;
import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FileMetadataResponse;
import com.yashsomani.secure_file_transfer.dto.FileVersionResponse;
import com.yashsomani.secure_file_transfer.dto.PageResponse;
import com.yashsomani.secure_file_transfer.entity.FileVersion;
import com.yashsomani.secure_file_transfer.entity.Folder;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FileShareRepository;
import com.yashsomani.secure_file_transfer.repository.FileVersionRepository;
import com.yashsomani.secure_file_transfer.repository.FolderRepository;
import com.yashsomani.secure_file_transfer.repository.ShareLinkRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * File management service with method-level authorization, folders, versioning,
 * duplicate detection, soft-delete trash/recovery, and bulk operations.
 */
@Service
public class FileService {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("uploadedAt", "fileSize", "originalFilename", "downloadCount");

    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final FileEncryptionService encryptionService;
    private final FileShareRepository fileShareRepository;
    private final FolderRepository folderRepository;
    private final FileVersionRepository fileVersionRepository;
    private final ShareLinkRepository shareLinkRepository;
    private final SecurityLogService securityLogService;

    public FileService(
            FileRepository fileRepository,
            UserRepository userRepository,
            FileEncryptionService encryptionService,
            FileShareRepository fileShareRepository,
            FolderRepository folderRepository,
            FileVersionRepository fileVersionRepository,
            ShareLinkRepository shareLinkRepository,
            SecurityLogService securityLogService) {

        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.fileShareRepository = fileShareRepository;
        this.folderRepository = folderRepository;
        this.fileVersionRepository = fileVersionRepository;
        this.shareLinkRepository = shareLinkRepository;
        this.securityLogService = securityLogService;
    }

    @PreAuthorize("authentication.name == #ownerEmail")
    public FileMetadata uploadFile(
            MultipartFile file,
            String ownerEmail) throws Exception {
        return uploadFile(file, ownerEmail, null);
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public FileMetadata uploadFile(
            MultipartFile file,
            String ownerEmail,
            Long folderId) throws Exception {

        User owner = getUser(ownerEmail);

        Folder folder = null;
        if (folderId != null) {
            folder = folderRepository.findByIdAndOwner(folderId, owner)
                    .orElseThrow(() -> new NoSuchElementException("Folder not found."));
        }

        String hash = encryptionService.calculateSha256(file);
        EncryptionResult encryptionResult = encryptionService.encryptFile(file);

        FileMetadata metadata = new FileMetadata();
        String safeOriginalName = file.getOriginalFilename() != null
                ? Paths.get(file.getOriginalFilename()).getFileName().toString()
                : "uploaded-file";
        metadata.setOriginalFilename(safeOriginalName);
        metadata.setEncryptedFilename(encryptionResult.encryptedFilename());
        metadata.setContentType(
                file.getContentType() != null
                        ? file.getContentType()
                        : "application/octet-stream");
        metadata.setFileSize(file.getSize());
        metadata.setSha256Hash(hash);
        metadata.setKeyVersion(encryptionResult.keyVersion());
        metadata.setWrappedDataKey(encryptionResult.wrappedDataKey());
        metadata.setEncryptionScheme(encryptionResult.encryptionScheme());
        metadata.setOwner(owner);
        metadata.setFolder(folder);

        FileMetadata saved = fileRepository.save(metadata);

        securityLogService.logFileActivity(
                owner.getEmail(),
                "FILE_UPLOAD",
                "Uploaded and encrypted \"" + saved.getOriginalFilename() + "\" (" + saved.getFileSize() + " bytes)",
                "SUCCESS",
                saved.getId()
        );

        return saved;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #ownerEmail")
    public List<FileMetadata> getMyFiles(String ownerEmail) {
        User owner = getUser(ownerEmail);
        return fileRepository.findByOwnerAndDeletedFalseOrderByUploadedAtDesc(owner);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #ownerEmail")
    public List<FileMetadataResponse> getMyFileResponses(String ownerEmail) {
        User owner = getUser(ownerEmail);
        return fileRepository.findByOwnerAndDeletedFalseOrderByUploadedAtDesc(owner)
                .stream()
                .map(FileMetadataResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #ownerEmail")
    public PageResponse<FileMetadataResponse> searchMyFiles(
            String ownerEmail,
            String query,
            String typeCategory,
            Long folderId,
            LocalDateTime fromDate,
            LocalDateTime toDate,
            boolean includeDeleted,
            String sortBy,
            String sortDir,
            int page,
            int size) {

        User owner = getUser(ownerEmail);
        String safeSort = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "uploadedAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, safeSort);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        PageRequest pageable = PageRequest.of(safePage, safeSize, sort);

        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;
        if (typeCategory == null || typeCategory.isBlank() || "ALL".equalsIgnoreCase(typeCategory)) {
            Page<FileMetadata> pageResult = fileRepository.searchFiles(
                    owner, includeDeleted, cleanQuery, folderId, fromDate, toDate, pageable);
            return PageResponse.from(pageResult.map(FileMetadataResponse::from));
        }

        String cat = typeCategory.trim().toUpperCase(Locale.ROOT);
        List<FileMetadataResponse> allFiltered = fileRepository.searchAllFiles(
                        owner, includeDeleted, cleanQuery, folderId, fromDate, toDate, sort)
                .stream()
                .filter(f -> matchesTypeCategory(f, cat))
                .map(FileMetadataResponse::from)
                .toList();

        int total = allFiltered.size();
        int fromIndex = Math.min(safePage * safeSize, total);
        int toIndex = Math.min(fromIndex + safeSize, total);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);

        return new PageResponse<>(
                allFiltered.subList(fromIndex, toIndex),
                safePage,
                safeSize,
                total,
                totalPages,
                toIndex < total,
                safePage > 0
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #ownerEmail")
    public List<FileMetadataResponse> findDuplicatesBySha256(String ownerEmail, String sha256Hash) {
        if (sha256Hash == null || sha256Hash.isBlank()) {
            return List.of();
        }
        User owner = getUser(ownerEmail);
        return fileRepository.findByOwnerAndSha256HashAndDeletedFalse(owner, sha256Hash.trim())
                .stream()
                .map(FileMetadataResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #ownerEmail")
    public FileMetadata getOwnedFile(Long fileId, String ownerEmail) {
        User owner = getUser(ownerEmail);
        return fileRepository.findByIdAndOwnerAndDeletedFalse(fileId, owner)
                .orElseThrow(() -> new IllegalArgumentException(
                        "File not found or access denied"));
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public FileMetadataResponse moveFileToFolder(Long fileId, Long folderId, String ownerEmail) {
        User owner = getUser(ownerEmail);
        FileMetadata file = fileRepository.findByIdAndOwnerAndDeletedFalse(fileId, owner)
                .orElseThrow(() -> new NoSuchElementException("File not found."));

        Folder target = null;
        if (folderId != null) {
            target = folderRepository.findByIdAndOwner(folderId, owner)
                    .orElseThrow(() -> new NoSuchElementException("Target folder not found."));
        }
        file.setFolder(target);
        return FileMetadataResponse.from(fileRepository.save(file));
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public FileMetadataResponse uploadNewVersion(
            Long fileId,
            MultipartFile newFile,
            String ownerEmail) throws Exception {

        User owner = getUser(ownerEmail);
        FileMetadata current = fileRepository.findByIdAndOwnerAndDeletedFalse(fileId, owner)
                .orElseThrow(() -> new NoSuchElementException("File not found."));

        // Archive current encrypted artifact safely without overwriting it
        fileVersionRepository.save(new FileVersion(current));

        String hash = encryptionService.calculateSha256(newFile);
        EncryptionResult enc = encryptionService.encryptFile(newFile);

        current.setVersionNumber(current.getVersionNumber() + 1);
        current.setEncryptedFilename(enc.encryptedFilename());
        current.setKeyVersion(enc.keyVersion());
        current.setWrappedDataKey(enc.wrappedDataKey());
        current.setEncryptionScheme(enc.encryptionScheme());
        current.setSha256Hash(hash);
        current.setFileSize(newFile.getSize());
        if (newFile.getContentType() != null) {
            current.setContentType(newFile.getContentType());
        }
        FileMetadata saved = fileRepository.save(current);

        securityLogService.logActivity(
                ownerEmail,
                "FILE_VERSION_UPLOADED",
                "Uploaded version v" + saved.getVersionNumber() + " of \"" + saved.getOriginalFilename() + "\"",
                "SUCCESS"
        );
        return FileMetadataResponse.from(saved);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #ownerEmail")
    public List<FileVersionResponse> getVersionHistory(Long fileId, String ownerEmail) {
        User owner = getUser(ownerEmail);
        FileMetadata file = fileRepository.findByIdAndOwner(fileId, owner)
                .orElseThrow(() -> new NoSuchElementException("File not found."));
        return fileVersionRepository.findByFileOrderByVersionNumberDesc(file)
                .stream()
                .map(FileVersionResponse::from)
                .toList();
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public FileMetadataResponse restoreVersion(Long fileId, Long versionId, String ownerEmail) {
        User owner = getUser(ownerEmail);
        FileMetadata current = fileRepository.findByIdAndOwnerAndDeletedFalse(fileId, owner)
                .orElseThrow(() -> new NoSuchElementException("File not found."));
        FileVersion target = fileVersionRepository.findByIdAndFile(versionId, current)
                .orElseThrow(() -> new NoSuchElementException("File version not found."));

        // Archive current active version before swapping
        fileVersionRepository.save(new FileVersion(current));

        int nextVersionNum = current.getVersionNumber() + 1;
        current.setEncryptedFilename(target.getEncryptedFilename());
        current.setKeyVersion(target.getKeyVersion());
        current.setWrappedDataKey(target.getWrappedDataKey());
        current.setEncryptionScheme(target.getEncryptionScheme());
        current.setSha256Hash(target.getSha256Hash());
        current.setFileSize(target.getFileSize());
        current.setContentType(target.getContentType());
        current.setVersionNumber(nextVersionNum);

        // Remove the restored record from archive so two rows don't reference the same .enc file
        fileVersionRepository.delete(target);

        FileMetadata saved = fileRepository.save(current);
        securityLogService.logActivity(
                ownerEmail,
                "FILE_VERSION_RESTORED",
                "Restored v" + target.getVersionNumber() + " as v" + nextVersionNum
                        + " for \"" + saved.getOriginalFilename() + "\"",
                "SUCCESS"
        );
        return FileMetadataResponse.from(saved);
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public void deleteMyFile(Long fileId, String ownerEmail) throws Exception {
        deleteMyFile(fileId, ownerEmail, false);
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public void deleteMyFile(Long fileId, String ownerEmail, boolean permanent) throws Exception {
        User owner = getUser(ownerEmail);

        FileMetadata file = fileRepository
                .findByIdAndOwner(fileId, owner)
                .orElseThrow(() -> new IllegalArgumentException(
                        "File not found or access denied"));

        if (!permanent) {
            file.setDeleted(true);
            file.setDeletedAt(LocalDateTime.now());
            fileRepository.save(file);

            securityLogService.logActivity(
                    owner.getEmail(),
                    "FILE_TRASHED",
                    "Moved \"" + file.getOriginalFilename() + "\" to Trash (File ID: " + file.getId() + ")",
                    "SUCCESS"
            );
            return;
        }

        if (fileShareRepository.existsAnyActiveShareForFile(file, LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Cannot permanently delete a file that still has active shares. Revoke shares first.");
        }

        List<FileVersion> versions = fileVersionRepository.findByFileOrderByVersionNumberDesc(file);
        for (FileVersion v : versions) {
            encryptionService.deleteStoredFiles(v.getEncryptedFilename());
        }
        fileVersionRepository.deleteByFile(file);

        shareLinkRepository.deleteByFile(file);
        fileShareRepository.deleteByFile(file);
        encryptionService.deleteStoredFiles(file.getEncryptedFilename());
        fileRepository.delete(file);

        securityLogService.logActivity(
                owner.getEmail(),
                "FILE_DELETE",
                "Permanently deleted \"" + file.getOriginalFilename() + "\" (File ID: " + file.getId() + ")",
                "SUCCESS"
        );
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public FileMetadataResponse restoreFromTrash(Long fileId, String ownerEmail) {
        User owner = getUser(ownerEmail);
        FileMetadata file = fileRepository.findByIdAndOwner(fileId, owner)
                .orElseThrow(() -> new NoSuchElementException("File not found."));
        if (!file.isDeleted()) {
            return FileMetadataResponse.from(file);
        }
        file.setDeleted(false);
        file.setDeletedAt(null);
        FileMetadata saved = fileRepository.save(file);

        securityLogService.logActivity(
                ownerEmail,
                "FILE_RESTORED",
                "Restored \"" + saved.getOriginalFilename() + "\" from Trash",
                "SUCCESS"
        );
        return FileMetadataResponse.from(saved);
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public int bulkDelete(List<Long> fileIds, String ownerEmail, boolean permanent) throws Exception {
        if (fileIds == null || fileIds.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Long id : fileIds) {
            deleteMyFile(id, ownerEmail, permanent);
            count++;
        }
        return count;
    }

    @Transactional
    public void recordDownload(FileMetadata file) {
        if (file == null || file.getId() == null) {
            return;
        }
        file.incrementDownloadCount();
        fileRepository.incrementDownloadCountById(file.getId());
    }

    private boolean matchesTypeCategory(FileMetadata file, String cat) {
        String ct = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase(Locale.ROOT) : "";
        return switch (cat) {
            case "IMAGE", "IMAGES" -> ct.startsWith("image/") || name.matches(".*\\.(png|jpg|jpeg|gif|webp|bmp|svg)$");
            case "PDF", "DOCUMENTS" -> ct.equals("application/pdf") || ct.contains("document")
                    || ct.contains("spreadsheet") || name.matches(".*\\.(pdf|doc|docx|xls|xlsx|ppt|pptx)$");
            case "TEXT", "CODE" -> ct.startsWith("text/") || ct.contains("json") || ct.contains("xml")
                    || name.matches(".*\\.(txt|md|json|csv|log|xml|yaml|yml|java|py|js|ts|css|html|sql)$");
            case "ARCHIVE", "ARCHIVES" -> ct.contains("zip") || ct.contains("tar") || ct.contains("gzip")
                    || ct.contains("compressed") || name.matches(".*\\.(zip|tar|gz|7z|rar)$");
            default -> true;
        };
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}
