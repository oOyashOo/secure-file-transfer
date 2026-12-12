package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.service.FileService;
import com.yashsomani.secure_file_transfer.service.FileShareService;
import com.yashsomani.secure_file_transfer.service.SecurityLogService;

import org.springframework.core.io.ByteArrayResource;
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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/files")
public class DownloadController {

    private static final org.slf4j.Logger logger =
            org.slf4j.LoggerFactory.getLogger(DownloadController.class);

    private static final long MAX_PREVIEW_BYTES = 25L * 1024L * 1024L;
    private static final Set<String> PREVIEW_IMAGE_TYPES = Set.of(
            "image/png", "image/jpeg", "image/jpg", "image/gif", "image/webp", "image/bmp");
    private static final Set<String> PREVIEW_TEXT_TYPES = Set.of(
            "application/json", "application/xml", "application/javascript", "application/x-yaml");
    private static final Set<String> PREVIEW_TEXT_EXTENSIONS = Set.of(
            "txt", "md", "json", "csv", "log", "xml", "yaml", "yml",
            "java", "py", "js", "ts", "css", "html", "sql", "properties", "sh", "bat");
    private static final Set<String> PREVIEW_IMAGE_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp", "bmp");

    private final FileService fileService;
    private final FileEncryptionService encryptionService;
    private final FileShareService fileShareService;
    private final SecurityLogService securityLogService;

    public DownloadController(
            FileService fileService,
            FileEncryptionService encryptionService,
            FileShareService fileShareService,
            SecurityLogService securityLogService) {

        this.fileService = fileService;
        this.encryptionService = encryptionService;
        this.fileShareService = fileShareService;
        this.securityLogService = securityLogService;
    }

    @PostMapping("/{fileId}/download")
    public ResponseEntity<StreamingResponseBody> downloadFile(
            @PathVariable Long fileId,
            Authentication authentication) {

        try {
            FileMetadata metadata = fileService.getOwnedFile(
                    fileId,
                    authentication.getName());

            MediaType contentType = parseContentType(metadata.getContentType());

            ContentDisposition disposition = ContentDisposition.attachment()
                    .filename(metadata.getOriginalFilename(), StandardCharsets.UTF_8)
                    .build();

            StreamingResponseBody streamingBody = outputStream -> {
                try {
                    encryptionService.decryptFileToStream(
                            metadata.getEncryptedFilename(),
                            metadata.getKeyVersion(),
                            outputStream);
                } catch (Exception e) {
                    logger.warn("Decryption failed for fileId={}: {}", fileId, e.getMessage());
                    throw new IOException("Decryption failed", e);
                }
            };

            securityLogService.logActivity(
                    authentication.getName(),
                    "FILE_DOWNLOAD",
                    "Downloaded \"" + metadata.getOriginalFilename() + "\" (File ID: " + fileId + ")",
                    "SUCCESS");

            return ResponseEntity.ok()
                    .contentType(contentType)
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .body(streamingBody);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/shares/{shareId}/download")
    public ResponseEntity<StreamingResponseBody> downloadSharedFile(
            @PathVariable Long shareId,
            Authentication authentication) {

        try {
            FileMetadata metadata = fileShareService.getSharedFile(
                    shareId,
                    authentication.getName());

            MediaType contentType = parseContentType(metadata.getContentType());

            ContentDisposition disposition = ContentDisposition.attachment()
                    .filename(metadata.getOriginalFilename(), StandardCharsets.UTF_8)
                    .build();

            StreamingResponseBody streamingBody = outputStream -> {
                try {
                    encryptionService.decryptFileToStream(
                            metadata.getEncryptedFilename(),
                            metadata.getKeyVersion(),
                            outputStream);
                } catch (Exception e) {
                    logger.warn("Decryption failed for shareId={}: {}", shareId, e.getMessage());
                    throw new IOException("Decryption failed", e);
                }
            };

            securityLogService.logActivity(
                    authentication.getName(),
                    "FILE_DOWNLOAD",
                    "Downloaded shared file \"" + metadata.getOriginalFilename() + "\" (Share ID: " + shareId + ")",
                    "SUCCESS");

            return ResponseEntity.ok()
                    .contentType(contentType)
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .body(streamingBody);

        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/{fileId}/preview")
    public ResponseEntity<Resource> previewOwnedFile(
            @PathVariable Long fileId,
            Authentication authentication) {
        try {
            FileMetadata metadata = fileService.getOwnedFile(
                    fileId,
                    authentication.getName());

            return buildPreviewResponse(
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
            FileMetadata metadata = fileShareService.getSharedFile(
                    shareId,
                    authentication.getName());

            return buildPreviewResponse(
                    metadata,
                    authentication.getName(),
                    "Previewed shared file \"" + metadata.getOriginalFilename() + "\" (Share ID: " + shareId + ")");

        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private ResponseEntity<Resource> buildPreviewResponse(
            FileMetadata metadata,
            String actorEmail,
            String logDetails) throws Exception {

        if (metadata.getFileSize() != null && metadata.getFileSize() > MAX_PREVIEW_BYTES) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        }

        MediaType previewType = resolvePreviewMediaType(
                metadata.getContentType(),
                metadata.getOriginalFilename());

        if (previewType == null) {
            return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).build();
        }

        Path tempDecrypted = encryptionService.decryptToTemporaryFile(
                metadata.getEncryptedFilename(),
                metadata.getKeyVersion());

        try {
            if (!verifySha256(tempDecrypted, metadata.getSha256Hash())) {
                return ResponseEntity.status(422).build();
            }

            byte[] bytes = Files.readAllBytes(tempDecrypted);
            Resource resource = new ByteArrayResource(bytes);

            ContentDisposition disposition = ContentDisposition.inline()
                    .filename(metadata.getOriginalFilename(), StandardCharsets.UTF_8)
                    .build();

            securityLogService.logActivity(
                    actorEmail,
                    "FILE_PREVIEW",
                    logDetails,
                    "SUCCESS");

            return ResponseEntity.ok()
                    .contentType(previewType)
                    .header("X-Content-Type-Options", "nosniff")
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .body(resource);
        } finally {
            Files.deleteIfExists(tempDecrypted);
        }
    }

    private MediaType resolvePreviewMediaType(String contentType, String filename) {
        String ct = contentType == null ? "" : contentType.trim().toLowerCase(Locale.ROOT);
        int semi = ct.indexOf(';');
        if (semi != -1) {
            ct = ct.substring(0, semi).trim();
        }

        String ext = "";
        if (filename != null) {
            int dot = filename.lastIndexOf('.');
            if (dot != -1 && dot < filename.length() - 1) {
                ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
            }
        }

        if ("application/pdf".equals(ct) || "pdf".equals(ext)) {
            return MediaType.APPLICATION_PDF;
        }

        if (PREVIEW_IMAGE_TYPES.contains(ct)) {
            return MediaType.parseMediaType(ct);
        }
        if (PREVIEW_IMAGE_EXTENSIONS.contains(ext)) {
            return switch (ext) {
                case "png" -> MediaType.IMAGE_PNG;
                case "gif" -> MediaType.IMAGE_GIF;
                case "webp" -> MediaType.parseMediaType("image/webp");
                case "bmp" -> MediaType.parseMediaType("image/bmp");
                default -> MediaType.IMAGE_JPEG;
            };
        }

        if (ct.startsWith("text/") || PREVIEW_TEXT_TYPES.contains(ct) || PREVIEW_TEXT_EXTENSIONS.contains(ext)) {
            return new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);
        }

        return null;
    }

    private boolean verifySha256(Path filePath, String expectedHash) throws Exception {
        if (expectedHash == null || expectedHash.isBlank()) {
            return true;
        }

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream inputStream = Files.newInputStream(filePath)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }
        }

        String actualHash = HexFormat.of().formatHex(digest.digest());
        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.US_ASCII),
                actualHash.getBytes(StandardCharsets.US_ASCII));
    }

    private MediaType parseContentType(String contentType) {
        try {
            return MediaType.parseMediaType(contentType);
        } catch (Exception e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
