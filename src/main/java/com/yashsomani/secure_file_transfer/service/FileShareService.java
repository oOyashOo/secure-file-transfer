package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FileShareResponse;
import com.yashsomani.secure_file_transfer.entity.FileShare;
import com.yashsomani.secure_file_transfer.entity.FileShare.SharePermission;
import com.yashsomani.secure_file_transfer.entity.FriendRequest.Status;
import com.yashsomani.secure_file_transfer.entity.ShareLink;
import com.yashsomani.secure_file_transfer.exception.ShareExpiredException;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FileShareRepository;
import com.yashsomani.secure_file_transfer.repository.FriendRequestRepository;
import com.yashsomani.secure_file_transfer.repository.ShareLinkRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

/**
 * File sharing service with method-level authorization, expiration,
 * permissions (DOWNLOAD vs VIEW_ONLY), download limits, and friends-only option.
 */
@Service
public class FileShareService {

    private static final DateTimeFormatter NOTIF_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private final FileShareRepository fileShareRepository;
    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final NotificationService notificationService;
    private final SecurityLogService securityLogService;

    public FileShareService(
            FileShareRepository fileShareRepository,
            FileRepository fileRepository,
            UserRepository userRepository,
            FriendRequestRepository friendRequestRepository,
            NotificationService notificationService,
            SecurityLogService securityLogService) {

        this.fileShareRepository = fileShareRepository;
        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.friendRequestRepository = friendRequestRepository;
        this.notificationService = notificationService;
        this.securityLogService = securityLogService;
    }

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
                toInstant(share.getSharedAt()),
                toInstant(share.getExpiresAt()),
                share.isExpired(),
                share.isRevoked(),
                share.getPermission().name(),
                share.getMaxDownloads(),
                share.getDownloadCount());
    }

    private static Instant toInstant(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.atZone(ZoneId.systemDefault()).toInstant();
    }

    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public FileShareResponse shareFile(
            Long fileId,
            String recipientEmail,
            String senderEmail) {
        return shareFile(fileId, recipientEmail, senderEmail, null, null, null, null, false);
    }

    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public FileShareResponse shareFile(
            Long fileId,
            String recipientEmail,
            String senderEmail,
            String expiryPreset,
            LocalDateTime customExpiresAt) {
        return shareFile(fileId, recipientEmail, senderEmail, expiryPreset, customExpiresAt, null, null, false);
    }

    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public FileShareResponse shareFile(
            Long fileId,
            String recipientEmail,
            String senderEmail,
            String expiryPreset,
            LocalDateTime customExpiresAt,
            String permissionStr,
            Integer maxDownloads,
            boolean friendsOnly) {

        User sender = userRepository.findByEmail(senderEmail)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found"));

        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() -> new IllegalArgumentException("Recipient not found"));

        if (sender.getId().equals(recipient.getId())) {
            throw new IllegalArgumentException("You cannot share a file with yourself");
        }

        if (friendsOnly && !areAcceptedFriends(sender, recipient)) {
            throw new IllegalArgumentException("Recipient must be an accepted friend.");
        }

        FileMetadata file = fileRepository
                .findByIdAndOwnerAndDeletedFalse(fileId, sender)
                .orElseThrow(() -> new IllegalArgumentException("File not found or access denied"));

        LocalDateTime now = LocalDateTime.now();

        if (fileShareRepository.existsActiveShare(file, recipient, now)) {
            throw new IllegalArgumentException("File is already shared with this user");
        }

        if (maxDownloads != null && maxDownloads < 1) {
            throw new IllegalArgumentException("Download limit must be at least 1.");
        }

        SharePermission permission = parsePermission(permissionStr);
        LocalDateTime resolvedExpiry = resolveExpiry(expiryPreset, customExpiresAt, now);

        FileShare fileShare = new FileShare();
        fileShare.setFile(file);
        fileShare.setSender(sender);
        fileShare.setRecipient(recipient);
        fileShare.setExpiresAt(resolvedExpiry);
        fileShare.setPermission(permission);
        fileShare.setMaxDownloads(maxDownloads);

        FileShare savedShare = fileShareRepository.save(fileShare);

        String expirySuffix = resolvedExpiry != null
                ? " (expires " + resolvedExpiry.format(NOTIF_DATE_FORMAT) + ")"
                : "";

        notificationService.createNotification(
                recipient.getEmail(),
                "FILE_SHARED",
                sender.getUsername() + " shared \"" + file.getOriginalFilename() + "\" with you" + expirySuffix + "."
        );

        securityLogService.logFileActivity(
                sender.getEmail(),
                "FILE_SHARE",
                "Shared \"" + file.getOriginalFilename() + "\" with " + recipient.getEmail()
                        + " [" + permission.name() + "]" + expirySuffix,
                "SUCCESS",
                file.getId()
        );

        return convertToResponse(savedShare);
    }

    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public List<FileShareResponse> shareFileBatch(
            Long fileId,
            List<String> recipientEmails,
            String senderEmail,
            String expiryPreset,
            LocalDateTime customExpiresAt,
            String permission,
            Integer maxDownloads,
            boolean friendsOnly) {

        if (recipientEmails == null || recipientEmails.isEmpty()) {
            throw new IllegalArgumentException("At least one recipient email is required.");
        }
        List<FileShareResponse> results = new ArrayList<>();
        for (String recipient : recipientEmails.stream().distinct().toList()) {
            results.add(shareFile(
                    fileId, recipient, senderEmail, expiryPreset,
                    customExpiresAt, permission, maxDownloads, friendsOnly));
        }
        return results;
    }

    public static SharePermission parsePermission(String value) {
        if (value == null || value.isBlank()) {
            return SharePermission.DOWNLOAD;
        }
        String norm = value.trim().toUpperCase(Locale.ROOT);
        if ("VIEW".equals(norm) || "VIEW_ONLY".equals(norm)) {
            return SharePermission.VIEW_ONLY;
        }
        if ("DOWNLOAD".equals(norm)) {
            return SharePermission.DOWNLOAD;
        }
        throw new IllegalArgumentException("Invalid permission: " + value);
    }

    public static LocalDateTime resolveExpiry(
            String expiryPreset,
            LocalDateTime customExpiresAt,
            LocalDateTime now) {

        String normalized = expiryPreset == null ? "" : expiryPreset.trim().toUpperCase(Locale.ROOT);

        if (normalized.isEmpty() || "NONE".equals(normalized) || "NEVER".equals(normalized)) {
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

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<FileShareResponse> getSharedWithMe(String email) {
        User recipient = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return fileShareRepository
                .findByRecipientAndRevokedFalseOrderBySharedAtDesc(recipient)
                .stream()
                .filter(share -> !share.isExpired() && !share.isDownloadLimitReached())
                .map(this::convertToResponse)
                .toList();
    }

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

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<FileShareResponse> getShareHistory(String email) {
        User sender = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return fileShareRepository
                .findBySenderOrderBySharedAtDesc(sender)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #recipientEmail")
    public FileMetadata getSharedFile(Long shareId, String recipientEmail) {
        return getSharedFile(shareId, recipientEmail, false);
    }

    @Transactional
    @PreAuthorize("authentication.name == #recipientEmail")
    public FileMetadata getSharedFileForDownload(Long shareId, String recipientEmail) {
        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        FileShare share = fileShareRepository
                .findWithFileByIdAndRecipientAndRevokedFalse(shareId, recipient)
                .orElseThrow(() -> new IllegalArgumentException("Shared file not found or access denied"));

        if (share.isExpired()) {
            throw new ShareExpiredException("This file share has expired.");
        }
        if (share.getPermission() == SharePermission.VIEW_ONLY) {
            throw new SecurityException("This share allows preview only; downloading is disabled.");
        }
        if (share.isDownloadLimitReached()) {
            throw new ShareExpiredException("Download limit reached for this share.");
        }

        share.incrementDownloadCount();
        fileShareRepository.save(share);

        notificationService.createNotification(
                share.getSender().getEmail(),
                "FILE_DOWNLOADED",
                recipient.getUsername() + " downloaded \"" + share.getFile().getOriginalFilename() + "\"."
        );

        return share.getFile();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #recipientEmail")
    public FileMetadata getSharedFile(Long shareId, String recipientEmail, boolean forPreview) {
        User recipient = userRepository.findByEmail(recipientEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        FileShare share = fileShareRepository
                .findWithFileByIdAndRecipientAndRevokedFalse(shareId, recipient)
                .orElseThrow(() -> new IllegalArgumentException("Shared file not found or access denied"));

        if (share.isExpired()) {
            throw new ShareExpiredException("This file share has expired.");
        }
        if (share.isDownloadLimitReached()) {
            throw new ShareExpiredException("Download limit reached for this share.");
        }
        if (!forPreview && share.getPermission() == SharePermission.VIEW_ONLY) {
            throw new SecurityException("This share allows preview only; downloading is disabled.");
        }

        return share.getFile();
    }

    @Transactional
    @PreAuthorize("authentication.name == #senderEmail")
    public void revokeShare(Long shareId, String senderEmail) {
        User sender = userRepository.findByEmail(senderEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        FileShare share = fileShareRepository.findById(shareId)
                .orElseThrow(() -> new NoSuchElementException("Share not found"));

        if (!share.getSender().getId().equals(sender.getId())) {
            throw new SecurityException("You are not authorized to revoke this share");
        }

        if (share.isRevoked()) {
            throw new IllegalArgumentException("Sharing access is already revoked");
        }

        share.setRevoked(true);
        fileShareRepository.save(share);

        notificationService.createNotification(
                share.getRecipient().getEmail(),
                "FILE_ACCESS_REVOKED",
                sender.getUsername() + " revoked your access to \"" + share.getFile().getOriginalFilename() + "\"."
        );

        securityLogService.logFileActivity(
                sender.getEmail(),
                "SHARE_REVOKE",
                "Revoked access to \"" + share.getFile().getOriginalFilename() + "\" from " + share.getRecipient().getEmail(),
                "SUCCESS",
                share.getFile().getId()
        );
    }

    @Transactional
    public int processExpiredShares() {
        List<FileShare> expired = fileShareRepository.findExpiredUnnotifiedShares(LocalDateTime.now());
        for (FileShare share : expired) {
            share.setExpiryNotified(true);
            fileShareRepository.save(share);

            notificationService.createNotification(
                    share.getSender().getEmail(),
                    "FILE_SHARE_EXPIRED",
                    "Your share of \"" + share.getFile().getOriginalFilename() + "\" with "
                            + share.getRecipient().getUsername() + " has expired."
            );
        }
        return expired.size();
    }

    private boolean areAcceptedFriends(User first, User second) {
        return friendRequestRepository.findBySenderAndRecipient(first, second)
                .filter(r -> r.getStatus() == Status.ACCEPTED)
                .isPresent()
                || friendRequestRepository.findBySenderAndRecipient(second, first)
                .filter(r -> r.getStatus() == Status.ACCEPTED)
                .isPresent();
    }
}
