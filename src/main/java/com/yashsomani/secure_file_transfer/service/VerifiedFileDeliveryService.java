package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.FileMetadata;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/**
 * Shared delivery pipeline for verified encrypted downloads and inline previews.
 * Decrypts and verifies both the AES-256-GCM tag and SHA-256 hash before releasing bytes.
 */
@Service
public class VerifiedFileDeliveryService {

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
    private static final Set<String> PREVIEW_VIDEO_TYPES = Set.of(
            "video/mp4", "video/webm", "video/ogg", "video/quicktime");
    private static final Set<String> PREVIEW_AUDIO_TYPES = Set.of(
            "audio/mpeg", "audio/mp3", "audio/wav", "audio/x-wav", "audio/ogg", "audio/mp4", "audio/webm");

    private final FileEncryptionService encryptionService;
    private final FileService fileService;
    private final SecurityLogService securityLogService;

    public VerifiedFileDeliveryService(
            FileEncryptionService encryptionService,
            FileService fileService,
            SecurityLogService securityLogService) {
        this.encryptionService = encryptionService;
        this.fileService = fileService;
        this.securityLogService = securityLogService;
    }

    public ResponseEntity<StreamingResponseBody> streamDownload(
            FileMetadata metadata,
            String actorEmail,
            String logDetails) throws Exception {

        Path tempDecrypted = encryptionService.decryptToTemporaryFile(
                metadata.getEncryptedFilename(),
                metadata.getKeyVersion(),
                metadata.getWrappedDataKey());

        try {
            if (!verifySha256(tempDecrypted, metadata.getSha256Hash())) {
                Files.deleteIfExists(tempDecrypted);
                securityLogService.logFileActivity(
                        actorEmail,
                        "INTEGRITY_FAILURE",
                        "SHA-256 integrity check failed for \"" + metadata.getOriginalFilename() + "\"",
                        "FAILED",
                        metadata.getId());
                return ResponseEntity.status(422).build();
            }
        } catch (Exception e) {
            Files.deleteIfExists(tempDecrypted);
            throw e;
        }

        long decryptedSize = Files.size(tempDecrypted);
        MediaType contentType = parseContentType(metadata.getContentType());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(metadata.getOriginalFilename(), StandardCharsets.UTF_8)
                .build();

        securityLogService.logFileActivity(
                actorEmail,
                "FILE_DOWNLOAD",
                logDetails,
                "SUCCESS",
                metadata.getId());
        fileService.recordDownload(metadata);

        StreamingResponseBody streamingBody = outputStream -> {
            try (InputStream in = Files.newInputStream(tempDecrypted)) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = in.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                outputStream.flush();
            } finally {
                Files.deleteIfExists(tempDecrypted);
            }
        };

        return ResponseEntity.ok()
                .contentType(contentType)
                .contentLength(decryptedSize)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(streamingBody);
    }

    public ResponseEntity<Resource> buildPreview(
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
                metadata.getKeyVersion(),
                metadata.getWrappedDataKey());

        try {
            if (!verifySha256(tempDecrypted, metadata.getSha256Hash())) {
                securityLogService.logFileActivity(
                        actorEmail,
                        "INTEGRITY_FAILURE",
                        "SHA-256 integrity check failed during preview for \"" + metadata.getOriginalFilename() + "\"",
                        "FAILED",
                        metadata.getId());
                return ResponseEntity.status(422).build();
            }

            byte[] bytes = Files.readAllBytes(tempDecrypted);
            Resource resource = new ByteArrayResource(bytes);

            ContentDisposition disposition = ContentDisposition.inline()
                    .filename(metadata.getOriginalFilename(), StandardCharsets.UTF_8)
                    .build();

            securityLogService.logFileActivity(
                    actorEmail,
                    "FILE_PREVIEW",
                    logDetails,
                    "SUCCESS",
                    metadata.getId());

            return ResponseEntity.ok()
                    .contentType(previewType)
                    .header("X-Content-Type-Options", "nosniff")
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .body(resource);
        } finally {
            Files.deleteIfExists(tempDecrypted);
        }
    }

    public boolean verifySha256(Path filePath, String expectedHash) throws Exception {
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
        if (PREVIEW_VIDEO_TYPES.contains(ct)) {
            return "video/quicktime".equals(ct) ? MediaType.valueOf("video/mp4") : MediaType.parseMediaType(ct);
        }
        if ("mp4".equals(ext) || "mov".equals(ext)) {
            return MediaType.valueOf("video/mp4");
        }
        if ("webm".equals(ext)) {
            return MediaType.valueOf("video/webm");
        }
        if ("ogv".equals(ext)) {
            return MediaType.valueOf("video/ogg");
        }
        if (PREVIEW_AUDIO_TYPES.contains(ct)) {
            return "audio/mp3".equals(ct) ? MediaType.valueOf("audio/mpeg") : MediaType.parseMediaType(ct);
        }
        if ("mp3".equals(ext)) {
            return MediaType.valueOf("audio/mpeg");
        }
        if ("wav".equals(ext)) {
            return MediaType.valueOf("audio/wav");
        }
        if ("ogg".equals(ext)) {
            return MediaType.valueOf("audio/ogg");
        }
        if ("m4a".equals(ext)) {
            return MediaType.valueOf("audio/mp4");
        }
        return null;
    }

    private MediaType parseContentType(String contentType) {
        try {
            return MediaType.parseMediaType(contentType);
        } catch (Exception e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
