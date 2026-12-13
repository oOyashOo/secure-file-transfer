package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.dto.ShareLinkResponse;
import com.yashsomani.secure_file_transfer.service.ShareLinkService;
import com.yashsomani.secure_file_transfer.service.VerifiedFileDeliveryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/share-links")
public class ShareLinkController {

    private final ShareLinkService shareLinkService;
    private final VerifiedFileDeliveryService deliveryService;
    private final String configuredPublicBaseUrl;

    public ShareLinkController(
            ShareLinkService shareLinkService,
            VerifiedFileDeliveryService deliveryService,
            @Value("${app.public-base-url:}") String configuredPublicBaseUrl) {
        this.shareLinkService = shareLinkService;
        this.deliveryService = deliveryService;
        this.configuredPublicBaseUrl = configuredPublicBaseUrl == null ? "" : configuredPublicBaseUrl.trim();
    }

    @PostMapping("/{fileId}")
    public ResponseEntity<ShareLinkResponse> createShareLink(
            @PathVariable Long fileId,
            @RequestParam(required = false) String expiryPreset,
            @RequestParam(required = false) String expiresAt,
            @RequestParam(required = false) String permission,
            @RequestParam(required = false) Integer maxDownloads,
            @RequestParam(required = false) String password,
            HttpServletRequest request,
            Authentication authentication) {

        LocalDateTime parsedExpiry = FileShareController.parseExpiryDateTime(expiresAt);
        String baseUrl = resolveBaseUrl(request);

        return ResponseEntity.ok(shareLinkService.createShareLink(
                fileId,
                authentication.getName(),
                expiryPreset,
                parsedExpiry,
                permission,
                maxDownloads,
                password,
                baseUrl
        ));
    }

    private String resolveBaseUrl(HttpServletRequest request) {
        if (!configuredPublicBaseUrl.isEmpty() && !configuredPublicBaseUrl.startsWith("CHANGE_ME")) {
            return configuredPublicBaseUrl.endsWith("/")
                    ? configuredPublicBaseUrl.substring(0, configuredPublicBaseUrl.length() - 1)
                    : configuredPublicBaseUrl;
        }
        return request.getScheme() + "://" + request.getServerName()
                + ((request.getServerPort() == 80 || request.getServerPort() == 443)
                ? "" : ":" + request.getServerPort());
    }

    @GetMapping
    public ResponseEntity<List<ShareLinkResponse>> getMyShareLinks(Authentication authentication) {
        return ResponseEntity.ok(shareLinkService.getMyShareLinks(authentication.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> revokeShareLink(
            @PathVariable Long id,
            Authentication authentication) {
        shareLinkService.revokeShareLink(id, authentication.getName());
        return ResponseEntity.ok(Map.of("message", "Share link revoked."));
    }

    @GetMapping("/public/{token}")
    public ResponseEntity<Map<String, Object>> getPublicInfo(@PathVariable String token) {
        return ResponseEntity.ok(shareLinkService.getPublicLinkInfo(token));
    }

    @PostMapping("/public/{token}/authorize")
    public ResponseEntity<Map<String, String>> authorizePublicDownload(
            @PathVariable String token,
            @RequestParam(required = false) String password,
            @RequestHeader(value = "X-Share-Password", required = false) String headerPassword) {

        String effectivePassword = (headerPassword != null && !headerPassword.isBlank()) ? headerPassword : password;
        String ticket = shareLinkService.issueDownloadTicket(token, effectivePassword);
        String downloadUrl = "/api/share-links/public/"
                + URLEncoder.encode(token, StandardCharsets.UTF_8)
                + "/download?ticket="
                + URLEncoder.encode(ticket, StandardCharsets.UTF_8);
        return ResponseEntity.ok(Map.of(
                "ticket", ticket,
                "downloadUrl", downloadUrl
        ));
    }

    @GetMapping("/public/{token}/download")
    public ResponseEntity<StreamingResponseBody> downloadPublicLinkGet(
            @PathVariable String token,
            @RequestParam(required = false) String ticket,
            @RequestHeader(value = "X-Share-Password", required = false) String headerPassword) throws Exception {

        FileMetadata metadata;
        if (ticket != null && !ticket.isBlank()) {
            metadata = shareLinkService.consumeDownloadTicketAndAuthorize(token, ticket);
        } else {
            shareLinkService.preflightDownloadCheck(token, headerPassword);
            metadata = shareLinkService.authorizePublicAccess(token, headerPassword, true);
        }
        return deliveryService.streamDownload(
                metadata,
                "public-link",
                "Public share link download for \"" + metadata.getOriginalFilename() + "\""
        );
    }

    @PostMapping("/public/{token}/download")
    public ResponseEntity<StreamingResponseBody> downloadPublicLink(
            @PathVariable String token,
            @RequestParam(required = false) String password,
            @RequestHeader(value = "X-Share-Password", required = false) String headerPassword) throws Exception {

        String effectivePassword = (headerPassword != null && !headerPassword.isBlank()) ? headerPassword : password;
        shareLinkService.preflightDownloadCheck(token, effectivePassword);
        FileMetadata metadata = shareLinkService.authorizePublicAccess(token, effectivePassword, true);
        return deliveryService.streamDownload(
                metadata,
                "public-link",
                "Public share link download for \"" + metadata.getOriginalFilename() + "\""
        );
    }

    @GetMapping("/public/{token}/preview")
    public ResponseEntity<Resource> previewPublicLink(
            @PathVariable String token,
            @RequestParam(required = false) String password,
            @RequestHeader(value = "X-Share-Password", required = false) String headerPassword) throws Exception {

        String effectivePassword = (headerPassword != null && !headerPassword.isBlank()) ? headerPassword : password;
        FileMetadata metadata = shareLinkService.authorizePublicAccess(token, effectivePassword, false);
        return deliveryService.buildPreview(
                metadata,
                "public-link",
                "Public share link preview for \"" + metadata.getOriginalFilename() + "\""
        );
    }
}
