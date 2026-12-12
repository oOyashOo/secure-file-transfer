package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.dto.FileShareResponse;
import com.yashsomani.secure_file_transfer.service.FileShareService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api/shares")
public class FileShareController {

    private final FileShareService fileShareService;

    public FileShareController(FileShareService fileShareService) {
        this.fileShareService = fileShareService;
    }

    @PostMapping("/{fileId}")
    public ResponseEntity<FileShareResponse> shareFile(
            @PathVariable Long fileId,
            @RequestParam String recipientEmail,
            @RequestParam(required = false) String expiryPreset,
            @RequestParam(required = false) String expiresAt,
            @RequestParam(required = false) String permission,
            @RequestParam(required = false) Integer maxDownloads,
            @RequestParam(defaultValue = "false") boolean friendsOnly,
            Authentication authentication) {

        LocalDateTime parsedExpiry = parseExpiryDateTime(expiresAt);

        return ResponseEntity.ok(
                fileShareService.shareFile(
                        fileId,
                        recipientEmail,
                        authentication.getName(),
                        expiryPreset,
                        parsedExpiry,
                        permission,
                        maxDownloads,
                        friendsOnly
                )
        );
    }

    @PostMapping("/{fileId}/batch")
    public ResponseEntity<List<FileShareResponse>> shareFileBatch(
            @PathVariable Long fileId,
            @RequestBody List<String> recipientEmails,
            @RequestParam(required = false) String expiryPreset,
            @RequestParam(required = false) String expiresAt,
            @RequestParam(required = false) String permission,
            @RequestParam(required = false) Integer maxDownloads,
            @RequestParam(defaultValue = "false") boolean friendsOnly,
            Authentication authentication) {

        LocalDateTime parsedExpiry = parseExpiryDateTime(expiresAt);

        return ResponseEntity.ok(
                fileShareService.shareFileBatch(
                        fileId,
                        recipientEmails,
                        authentication.getName(),
                        expiryPreset,
                        parsedExpiry,
                        permission,
                        maxDownloads,
                        friendsOnly
                )
        );
    }

    @GetMapping("/received")
    public ResponseEntity<List<FileShareResponse>> getSharedWithMe(
            Authentication authentication) {

        return ResponseEntity.ok(
                fileShareService.getSharedWithMe(authentication.getName())
        );
    }

    @GetMapping("/sent")
    public ResponseEntity<List<FileShareResponse>> getSharedByMe(
            Authentication authentication) {

        return ResponseEntity.ok(
                fileShareService.getSharedByMe(authentication.getName())
        );
    }

    @GetMapping("/history")
    public ResponseEntity<List<FileShareResponse>> getShareHistory(
            Authentication authentication) {

        return ResponseEntity.ok(
                fileShareService.getShareHistory(authentication.getName())
        );
    }

    @DeleteMapping("/{shareId}")
    public ResponseEntity<String> revokeShare(
            @PathVariable Long shareId,
            Authentication authentication) {

        fileShareService.revokeShare(shareId, authentication.getName());

        return ResponseEntity.ok("File sharing revoked successfully.");
    }

    public static LocalDateTime parseExpiryDateTime(String expiresAt) {
        if (expiresAt == null || expiresAt.isBlank()) {
            return null;
        }
        String trimmed = expiresAt.trim();
        try {
            return LocalDateTime.parse(trimmed);
        } catch (DateTimeParseException e) {
            try {
                return OffsetDateTime.parse(trimmed)
                        .atZoneSameInstant(ZoneId.systemDefault())
                        .toLocalDateTime();
            } catch (DateTimeParseException ignored) {
                throw new IllegalArgumentException("Invalid expiry date format.");
            }
        }
    }
}
