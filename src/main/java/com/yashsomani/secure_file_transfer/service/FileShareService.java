package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.dto.FileShareResponse;
import com.yashsomani.secure_file_transfer.entity.FileShare;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FileShareRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * File sharing service with method-level authorization.
 *
 * <p>Authorization is enforced at the service layer using {@code @PreAuthorize}
 * to ensure that only the file owner can share, and only the sender can revoke.</p>
 */
@Service
public class FileShareService {

    private static final DateTimeFormatter NOTIF_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private final FileShareRepository fileShareRepository;
    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final SecurityLogService securityLogService;

    public FileShareService(
            FileShareRepository fileShareRepository,
            FileRepository fileRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            SecurityLogService securityLogService) {

        this.fileShareRepository = fileShareRepository;
        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.securityLogService = securityLogService;
    }

    // Convert FileShare entity into DTO
    private FileShareResponse convertToResponse(FileShare share) {

        FileMetadata file = share.getFile();

        return new FileShareResponse(
                share.getId(),
                file.getId(),
                file.getOriginalFilename(),
                file.getContentType(),
                file.getFileSize(),
                share.getSender().getUsername(),
                share.getRecipient().getUsername(),
                share.getSharedAt(),
                share.getExpiresAt(),
                share.isExpired());
    }

    // Backward-compatible overload
    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public FileShareResponse shareFile(
            Long fileId,
            String recipientEmail,
            String senderEmail) {
        return shareFile(fileId, recipientEmail, senderEmail, null, null);
    }

    // Share a file with another user with optional expiry
    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public FileShareResponse shareFile(
            Long fileId,
            String recipientEmail,
            String senderEmail,
            String expiryPreset,
            LocalDateTime customExpiresAt) {

        User sender = userRepository.findByEmail(senderEmail)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found"));

        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() -> new IllegalArgumentException("Recipient not found"));

        if (sender.getId().equals(recipient.getId())) {
            throw new IllegalArgumentException(
                    "You cannot share a file with yourself");
        }

        FileMetadata file = fileRepository
                .findByIdAndOwner(fileId, sender)
                .orElseThrow(() -> new IllegalArgumentException(
                        "File not found or access denied"));

        LocalDateTime now = LocalDateTime.now();

        if (fileShareRepository.existsActiveShare(file, recipient, now)) {
            throw new IllegalArgumentException(
                    "File is already shared with this user");
        }

        LocalDateTime resolvedExpiry = resolveExpiry(expiryPreset, customExpiresAt, now);

        FileShare fileShare = new FileShare();

        fileShare.setFile(file);
        fileShare.setSender(sender);
        fileShare.setRecipient(recipient);
        fileShare.setExpiresAt(resolvedExpiry);

        FileShare savedShare = fileShareRepository.save(fileShare);

        String expirySuffix = resolvedExpiry != null
                ? " (expires " + resolvedExpiry.format(NOTIF_DATE_FORMAT) + ")"
                : "";

        notificationService.createNotification(
                recipient.getEmail(),
                "FILE_RECEIVED",
                sender.getUsername() + " shared \"" + file.getOriginalFilename() + "\" with you" + expirySuffix + "."
        );

        notificationService.createNotification(
                sender.getEmail(),
                "FILE_SHARED",
                "You shared \"" + file.getOriginalFilename() + "\" with " + recipient.getUsername() + expirySuffix + "."
        );

        securityLogService.logActivity(
                sender.getEmail(),
                "FILE_SHARE",
                "Shared \"" + file.getOriginalFilename() + "\" with " + recipient.getEmail() + expirySuffix,
                "SUCCESS"
        );

        return convertToResponse(savedShare);
    }

    private LocalDateTime resolveExpiry(
            String expiryPreset,
            LocalDateTime customExpiresAt,
            LocalDateTime now) {

        String normalized = expiryPreset == null ? "" : expiryPreset.trim().toUpperCase(Locale.ROOT);

        if (normalized.isEmpty() || "NONE".equals(normalized)) {
            if (customExpiresAt != null) {
                if (!customExpiresAt.isAfter(now)) {
                    throw new IllegalArgumentException("Expiry date must be in the future.");
                }
                return customExpiresAt;
            }
            return null;
        }

        return switch (normalized) {
            case "1H", "1_HOUR" -> now.plusHours(1);
            case "24H", "24_HOURS", "1D" -> now.plusHours(24);
            case "7D", "7_DAYS" -> now.plusDays(7);
            case "CUSTOM" -> {
                if (customExpiresAt == null) {
                    throw new IllegalArgumentException("Please select a custom expiry date and time.");
                }
                if (!customExpiresAt.isAfter(now)) {
                    throw new IllegalArgumentException("Expiry date must be in the future.");
                }
                yield customExpiresAt;
            }
            default -> throw new IllegalArgumentException("Invalid expiry option: " + expiryPreset);
        };
    }

    // Get active files shared with the logged-in user
    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<FileShareResponse> getSharedWithMe(String email) {

        User recipient = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return fileShareRepository
                .findByRecipientAndRevokedFalseOrderBySharedAtDesc(recipient)
                .stream()
                .filter(share -> !share.isExpired())
                .map(this::convertToResponse)
                .toList();
    }

    // Get files shared by the logged-in user
    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<FileShareResponse> getSharedByMe(String email) {

        User sender = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return fileShareRepository
                .findBySenderAndRevokedFalseOrderBySharedAtDesc(sender)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get a file shared with the logged-in recipient
    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #recipientEmail")
    public FileMetadata getSharedFile(Long shareId, String recipientEmail) {

        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        FileShare share = fileShareRepository
                .findWithFileByIdAndRecipientAndRevokedFalse(shareId, recipient)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Shared file not found or access denied"));

        if (share.isExpired()) {
            throw new IllegalArgumentException("This file share has expired.");
        }

        return share.getFile();
    }

    // Revoke sharing access
    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public void revokeShare(Long shareId, String senderEmail) {

        User sender = userRepository.findByEmail(senderEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        FileShare share = fileShareRepository.findById(shareId)
                .orElseThrow(() -> new IllegalArgumentException("Share not found"));

        if (!share.getSender().getId().equals(sender.getId())) {
            throw new IllegalArgumentException(
                    "You are not authorized to revoke this share");
        }

        if (share.isRevoked()) {
            throw new IllegalArgumentException(
                    "Sharing access is already revoked");
        }

        share.setRevoked(true);
        fileShareRepository.save(share);

        notificationService.createNotification(
                share.getRecipient().getEmail(),
                "ACCESS_REVOKED",
                sender.getUsername() + " revoked your access to \"" + share.getFile().getOriginalFilename() + "\"."
        );

        securityLogService.logActivity(
                sender.getEmail(),
                "SHARE_REVOKE",
                "Revoked access to \"" + share.getFile().getOriginalFilename() + "\" from " + share.getRecipient().getEmail(),
                "SUCCESS"
        );
    }
}