package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.exception.ShareExpiredException;
import com.yashsomani.secure_file_transfer.service.FileService;
import com.yashsomani.secure_file_transfer.service.FileShareService;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;
import com.yashsomani.secure_file_transfer.service.VerifiedFileDeliveryService;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@RestController
@RequestMapping("/api/files")
public class DownloadController {

    private static final org.slf4j.Logger logger =
            org.slf4j.LoggerFactory.getLogger(DownloadController.class);

    private final FileService fileService;
    private final FileEncryptionService encryptionService;
    private final FileShareService fileShareService;
    private final SecurityLogService securityLogService;
    private final VerifiedFileDeliveryService deliveryService;

    public DownloadController(
            FileService fileService,
            FileEncryptionService encryptionService,
            FileShareService fileShareService,
            SecurityLogService securityLogService,
            VerifiedFileDeliveryService deliveryService) {

        this.fileService = fileService;
        this.encryptionService = encryptionService;
        this.fileShareService = fileShareService;
        this.securityLogService = securityLogService;
        this.deliveryService = deliveryService;
    }

    @PostMapping("/{fileId}/download")
    public ResponseEntity<StreamingResponseBody> downloadFile(
            @PathVariable Long fileId,
            Authentication authentication) {

        try {
            FileMetadata metadata = fileService.getOwnedFile(fileId, authentication.getName());
            return deliveryService.streamDownload(
                    metadata,
                    authentication.getName(),
                    "Downloaded \"" + metadata.getOriginalFilename() + "\" (File ID: " + fileId + ")");
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            logger.warn("Download failed for fileId={}: {}", fileId, e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/shares/{shareId}/download")
    public ResponseEntity<StreamingResponseBody> downloadSharedFile(
            @PathVariable Long shareId,
            Authentication authentication) {

        try {
            FileMetadata metadata = fileShareService.getSharedFileForDownload(shareId, authentication.getName());
            return deliveryService.streamDownload(
                    metadata,
                    authentication.getName(),
                    "Downloaded shared file \"" + metadata.getOriginalFilename() + "\" (Share ID: " + shareId + ")");
        } catch (ShareExpiredException e) {
            return ResponseEntity.status(HttpStatus.GONE).build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            logger.warn("Shared download failed for shareId={}: {}", shareId, e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/{fileId}/preview")
    public ResponseEntity<Resource> previewOwnedFile(
            @PathVariable Long fileId,
            Authentication authentication) {
        try {
            FileMetadata metadata = fileService.getOwnedFile(fileId, authentication.getName());
            return deliveryService.buildPreview(
                    metadata,
                    authentication.getName(),
                    "Previewed \"" + metadata.getOriginalFilename() + "\" (File ID: " + fileId + ")");
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/shares/{shareId}/preview")
    public ResponseEntity<Resource> previewSharedFile(
            @PathVariable Long shareId,
            Authentication authentication) {
        try {
            FileMetadata metadata = fileShareService.getSharedFile(shareId, authentication.getName(), true);
            return deliveryService.buildPreview(
                    metadata,
                    authentication.getName(),
                    "Previewed shared file \"" + metadata.getOriginalFilename() + "\" (Share ID: " + shareId + ")");
        } catch (ShareExpiredException e) {
            return ResponseEntity.status(HttpStatus.GONE).build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/bulk-download")
    public ResponseEntity<StreamingResponseBody> bulkDownload(
            @RequestBody List<Long> fileIds,
            Authentication authentication) {
        if (fileIds == null || fileIds.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        String email = authentication.getName();
        List<FileMetadata> files = fileIds.stream()
                .distinct()
                .map(id -> fileService.getOwnedFile(id, email))
                .toList();

        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("securevault-bundle.zip", StandardCharsets.UTF_8)
                .build();

        StreamingResponseBody body = outputStream -> {
            try (ZipOutputStream zipOut = new ZipOutputStream(outputStream)) {
                Set<String> usedNames = new java.util.HashSet<>();
                for (FileMetadata meta : files) {
                    Path temp = null;
                    try {
                        temp = encryptionService.decryptToTemporaryFile(
                                meta.getEncryptedFilename(), meta.getKeyVersion(), meta.getWrappedDataKey());
                        if (!deliveryService.verifySha256(temp, meta.getSha256Hash())) {
                            throw new IOException("Integrity check failed for " + meta.getOriginalFilename());
                        }
                        String entryName = uniqueZipName(meta.getOriginalFilename(), usedNames);
                        zipOut.putNextEntry(new ZipEntry(entryName));
                        Files.copy(temp, zipOut);
                        zipOut.closeEntry();
                        fileService.recordDownload(meta);
                    } catch (Exception e) {
                        throw new IOException("Bulk download failed", e);
                    } finally {
                        if (temp != null) {
                            Files.deleteIfExists(temp);
                        }
                    }
                }
                zipOut.finish();
            }
            securityLogService.logActivity(
                    email,
                    "FILE_BULK_DOWNLOAD",
                    "Downloaded " + files.size() + " file(s) as ZIP archive",
                    "SUCCESS");
        };

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(body);
    }

    private String uniqueZipName(String name, Set<String> used) {
        String base = (name == null || name.isBlank()) ? "file" : name;
        String candidate = base;
        int counter = 1;
        while (!used.add(candidate)) {
            int dot = base.lastIndexOf('.');
            if (dot > 0) {
                candidate = base.substring(0, dot) + " (" + counter + ")" + base.substring(dot);
            } else {
                candidate = base + " (" + counter + ")";
            }
            counter++;
        }
        return candidate;
    }
}
