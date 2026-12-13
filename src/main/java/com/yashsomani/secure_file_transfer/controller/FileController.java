package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.dto.FileMetadataResponse;
import com.yashsomani.secure_file_transfer.dto.FileVersionResponse;
import com.yashsomani.secure_file_transfer.dto.PageResponse;
import com.yashsomani.secure_file_transfer.dto.SecurityLogResponse;
import com.yashsomani.secure_file_transfer.service.FileService;
import com.yashsomani.secure_file_transfer.service.FileValidationService;
import com.yashsomani.secure_file_transfer.service.MalwareScanService;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;
    private final FileValidationService validationService;
    private final MalwareScanService malwareScanService;
    private final SecurityLogService securityLogService;

    public FileController(
            FileService fileService,
            FileValidationService validationService,
            MalwareScanService malwareScanService,
            SecurityLogService securityLogService) {
        this.fileService = fileService;
        this.validationService = validationService;
        this.malwareScanService = malwareScanService;
        this.securityLogService = securityLogService;
    }

    @GetMapping("/my-files")
    public ResponseEntity<List<FileMetadataResponse>> getMyFiles(Authentication authentication) {
        return ResponseEntity.ok(fileService.getMyFileResponses(authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<FileMetadataResponse>> searchFiles(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long folderId,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "false") boolean trash,
            @RequestParam(defaultValue = "uploadedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        return ResponseEntity.ok(fileService.searchMyFiles(
                authentication.getName(),
                q,
                type,
                folderId,
                parseOptionalDate(fromDate),
                parseOptionalDate(toDate),
                trash,
                sortBy,
                sortDir,
                page,
                size
        ));
    }

    @GetMapping("/duplicates")
    public ResponseEntity<List<FileMetadataResponse>> checkDuplicates(
            @RequestParam String sha256,
            Authentication authentication) {
        return ResponseEntity.ok(fileService.findDuplicatesBySha256(authentication.getName(), sha256));
    }

    @PatchMapping("/{fileId}/move")
    public ResponseEntity<FileMetadataResponse> moveToFolder(
            @PathVariable Long fileId,
            @RequestParam(required = false) Long folderId,
            Authentication authentication) {
        return ResponseEntity.ok(fileService.moveFileToFolder(fileId, folderId, authentication.getName()));
    }

    @PostMapping("/{fileId}/versions")
    public ResponseEntity<FileMetadataResponse> uploadNewVersion(
            @PathVariable Long fileId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) throws Exception {
        validationService.validateUpload(file);
        try (var in = file.getInputStream()) {
            malwareScanService.scanInputStream(in);
        }
        return ResponseEntity.ok(fileService.uploadNewVersion(fileId, file, authentication.getName()));
    }

    @GetMapping("/{fileId}/versions")
    public ResponseEntity<List<FileVersionResponse>> getVersions(
            @PathVariable Long fileId,
            Authentication authentication) {
        return ResponseEntity.ok(fileService.getVersionHistory(fileId, authentication.getName()));
    }

    @PostMapping("/{fileId}/versions/{versionId}/restore")
    public ResponseEntity<FileMetadataResponse> restoreVersion(
            @PathVariable Long fileId,
            @PathVariable Long versionId,
            Authentication authentication) {
        return ResponseEntity.ok(fileService.restoreVersion(fileId, versionId, authentication.getName()));
    }

    @PostMapping("/{fileId}/restore")
    public ResponseEntity<FileMetadataResponse> restoreFromTrash(
            @PathVariable Long fileId,
            Authentication authentication) {
        return ResponseEntity.ok(fileService.restoreFromTrash(fileId, authentication.getName()));
    }

    @GetMapping("/{fileId}/timeline")
    public ResponseEntity<List<SecurityLogResponse>> getFileTimeline(
            @PathVariable Long fileId,
            Authentication authentication) {
        // Verify ownership first
        fileService.getOwnedFile(fileId, authentication.getName());
        return ResponseEntity.ok(securityLogService.getTimelineForFile(fileId));
    }

    @PostMapping("/bulk-delete")
    public ResponseEntity<Map<String, Object>> bulkDelete(
            @RequestBody List<Long> fileIds,
            @RequestParam(defaultValue = "false") boolean permanent,
            Authentication authentication) throws Exception {
        int count = fileService.bulkDelete(fileIds, authentication.getName(), permanent);
        return ResponseEntity.ok(Map.of(
                "deletedCount", count,
                "permanent", permanent
        ));
    }

    private LocalDateTime parseOptionalDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date filter format.");
        }
    }
}
