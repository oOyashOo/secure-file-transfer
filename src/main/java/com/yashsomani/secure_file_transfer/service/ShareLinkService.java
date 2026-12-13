package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.ShareLinkResponse;
import com.yashsomani.secure_file_transfer.entity.FileShare.SharePermission;
import com.yashsomani.secure_file_transfer.entity.ShareLink;
import com.yashsomani.secure_file_transfer.exception.ShareExpiredException;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.ShareLinkRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ShareLinkService {

    private record DownloadTicket(String tokenHash, Instant expiresAt) {}

    private final ShareLinkRepository shareLinkRepository;
    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final QrCodeService qrCodeService;
    private final SecurityLogService securityLogService;
    private final NotificationService notificationService;
    private final FileEncryptionService encryptionService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, DownloadTicket> downloadTickets = new ConcurrentHashMap<>();

    public ShareLinkService(
            ShareLinkRepository shareLinkRepository,
            FileRepository fileRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            QrCodeService qrCodeService,
            SecurityLogService securityLogService,
            NotificationService notificationService,
            FileEncryptionService encryptionService) {
        this.shareLinkRepository = shareLinkRepository;
        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.qrCodeService = qrCodeService;
        this.securityLogService = securityLogService;
        this.notificationService = notificationService;
        this.encryptionService = encryptionService;
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public ShareLinkResponse createShareLink(
            Long fileId,
            String ownerEmail,
            String expiryPreset,
            LocalDateTime customExpiresAt,
            String permissionStr,
            Integer maxDownloads,
            String password,
            String baseUrl) {

        User owner = getUser(ownerEmail);
        FileMetadata file = fileRepository.findByIdAndOwnerAndDeletedFalse(fileId, owner)
                .orElseThrow(() -> new IllegalArgumentException("File not found or access denied."));

        if (maxDownloads != null && maxDownloads < 1) {
            throw new IllegalArgumentException("Download limit must be at least 1.");
        }

        SharePermission permission = FileShareService.parsePermission(permissionStr);
        LocalDateTime expiresAt = FileShareService.resolveExpiry(expiryPreset, customExpiresAt, LocalDateTime.now());
        String passwordHash = (password != null && !password.isBlank())
                ? passwordEncoder.encode(password)
                : null;

        byte[] tokenBytes = new byte[24];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash = sha256Hex(rawToken);

        ShareLink saved = shareLinkRepository.save(new ShareLink(
                tokenHash, file, owner, permission, passwordHash, expiresAt, maxDownloads));

        String shareUrl = (baseUrl != null ? baseUrl : "") + "/share-link.html?token=" + rawToken;
        String qrSvg = qrCodeService.generateQrSvg(shareUrl, 200);

        securityLogService.logFileActivity(
                ownerEmail,
                "SHARE_LINK_CREATED",
                "Created secure share link for \"" + file.getOriginalFilename() + "\" [" + permission.name() + "]",
                "SUCCESS",
                file.getId()
        );

        return new ShareLinkResponse(
                saved.getId(),
                file.getId(),
                file.getOriginalFilename(),
                saved.getPermission().name(),
                saved.isPasswordProtected(),
                toInstant(saved.getExpiresAt()),
                saved.isExpired(),
                saved.isRevoked(),
                saved.getMaxDownloads(),
                saved.getDownloadCount(),
                toInstant(saved.getCreatedAt()),
                shareUrl,
                qrSvg
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #ownerEmail")
    public List<ShareLinkResponse> getMyShareLinks(String ownerEmail) {
        User owner = getUser(ownerEmail);
        return shareLinkRepository.findByOwnerOrderByCreatedAtDesc(owner)
                .stream()
                .map(link -> new ShareLinkResponse(
                        link.getId(),
                        link.getFile().getId(),
                        link.getFile().getOriginalFilename(),
                        link.getPermission().name(),
                        link.isPasswordProtected(),
                        toInstant(link.getExpiresAt()),
                        link.isExpired(),
                        link.isRevoked(),
                        link.getMaxDownloads(),
                        link.getDownloadCount(),
                        toInstant(link.getCreatedAt()),
                        null,
                        null
                ))
                .toList();
    }

    @Transactional
    @PreAuthorize("authentication.name == #ownerEmail")
    public void revokeShareLink(Long linkId, String ownerEmail) {
        User owner = getUser(ownerEmail);
        ShareLink link = shareLinkRepository.findByIdAndOwner(linkId, owner)
                .orElseThrow(() -> new NoSuchElementException("Share link not found."));
        if (link.isRevoked()) {
            throw new IllegalArgumentException("Share link is already revoked.");
        }
        link.setRevoked(true);
        shareLinkRepository.save(link);
        securityLogService.logFileActivity(
                ownerEmail,
                "SHARE_LINK_REVOKED",
                "Revoked share link #" + linkId + " for \"" + link.getFile().getOriginalFilename() + "\"",
                "SUCCESS",
                link.getFile().getId()
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPublicLinkInfo(String rawToken) {
        ShareLink link = resolveValidLink(rawToken);
        FileMetadata file = link.getFile();

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("fileName", file.getOriginalFilename());
        info.put("contentType", file.getContentType());
        info.put("fileSize", file.getFileSize());
        info.put("sharedBy", link.getOwner().getUsername());
        info.put("permission", link.getPermission().name());
        info.put("passwordProtected", link.isPasswordProtected());
        info.put("createdAt", toInstant(link.getCreatedAt()));
        info.put("expiresAt", toInstant(link.getExpiresAt()));
        info.put("maxDownloads", link.getMaxDownloads());
        info.put("downloadCount", link.getDownloadCount());
        return info;
    }

    @Transactional(readOnly = true)
    public void preflightDownloadCheck(String rawToken, String password) {
        ShareLink link = resolveValidLink(rawToken);
        validateLinkCredentials(link, password, true);
        FileMetadata file = link.getFile();
        encryptionService.verifyArtifactAvailable(file.getEncryptedFilename(), file.getKeyVersion());
    }

    @Transactional(readOnly = true)
    public String issueDownloadTicket(String rawToken, String password) {
        preflightDownloadCheck(rawToken, password);
        ShareLink link = resolveValidLink(rawToken);

        pruneExpiredTickets();
        byte[] ticketBytes = new byte[24];
        secureRandom.nextBytes(ticketBytes);
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(ticketBytes);
        downloadTickets.put(ticket, new DownloadTicket(link.getTokenHash(), Instant.now().plusSeconds(120)));
        return ticket;
    }

    @Transactional
    public FileMetadata consumeDownloadTicketAndAuthorize(String rawToken, String ticket) {
        if (rawToken == null || rawToken.isBlank() || ticket == null || ticket.isBlank()) {
            throw new SecurityException("Download authorization ticket is required.");
        }
        DownloadTicket entry = downloadTickets.remove(ticket.trim());
        String expectedTokenHash = sha256Hex(rawToken.trim());
        if (entry == null || entry.expiresAt().isBefore(Instant.now())
                || !MessageDigest.isEqual(
                        entry.tokenHash().getBytes(StandardCharsets.US_ASCII),
                        expectedTokenHash.getBytes(StandardCharsets.US_ASCII))) {
            throw new SecurityException("Download authorization expired. Please retry.");
        }

        ShareLink link = resolveValidLink(rawToken);
        if (link.getPermission() == SharePermission.VIEW_ONLY) {
            throw new SecurityException("This share link allows preview only; downloading is disabled.");
        }
        return recordAuthorizedAccess(link, true);
    }

    @Transactional
    public FileMetadata authorizePublicAccess(String rawToken, String password, boolean isDownload) {
        ShareLink link = resolveValidLink(rawToken);
        validateLinkCredentials(link, password, isDownload);
        return recordAuthorizedAccess(link, isDownload);
    }

    private void validateLinkCredentials(ShareLink link, String password, boolean isDownload) {
        if (isDownload && link.getPermission() == SharePermission.VIEW_ONLY) {
            throw new SecurityException("This share link allows preview only; downloading is disabled.");
        }
        if (link.isPasswordProtected()) {
            if (password == null || !passwordEncoder.matches(password, link.getPasswordHash())) {
                throw new SecurityException("Incorrect share link password.");
            }
        }
    }

    private FileMetadata recordAuthorizedAccess(ShareLink link, boolean isDownload) {
        FileMetadata file = link.getFile();

        link.setLastAccessedAt(LocalDateTime.now());
        if (isDownload) {
            link.incrementDownloadCount();
            notificationService.createNotification(
                    link.getOwner().getEmail(),
                    "FILE_DOWNLOADED",
                    "Your shared link for \"" + file.getOriginalFilename() + "\" was downloaded."
            );
        }
        shareLinkRepository.save(link);
        return file;
    }

    private void pruneExpiredTickets() {
        Instant now = Instant.now();
        downloadTickets.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
    }

    private ShareLink resolveValidLink(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new NoSuchElementException("Invalid share link.");
        }
        ShareLink link = shareLinkRepository.findWithFileByTokenHash(sha256Hex(rawToken.trim()))
                .orElseThrow(() -> new NoSuchElementException("Share link not found."));

        if (link.isRevoked() || link.getFile().isDeleted()) {
            throw new ShareExpiredException("This share link has been revoked.");
        }
        if (link.isExpired()) {
            throw new ShareExpiredException("This share link has expired.");
        }
        if (link.isDownloadLimitReached()) {
            throw new ShareExpiredException("This share link has reached its maximum download limit.");
        }
        return link;
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private Instant toInstant(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.atZone(ZoneId.systemDefault()).toInstant();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
    }
}
