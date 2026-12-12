package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.dto.ShareLinkResponse;
import com.yashsomani.secure_file_transfer.service.ShareLinkService;
import com.yashsomani.secure_file_transfer.service.VerifiedFileDeliveryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/share-links")
public class ShareLinkController {

    private final ShareLinkService shareLinkService;
    private final VerifiedFileDeliveryService deliveryService;

    public ShareLinkController(
            ShareLinkService shareLinkService,
            VerifiedFileDeliveryService deliveryService) {
        this.shareLinkService = shareLinkService;
        this.deliveryService = deliveryService;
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
        String baseUrl = request.getScheme() + "://" + request.getServerName()
                + ((request.getServerPort() == 80 || request.getServerPort() == 443)
                ? "" : ":" + request.getServerPort());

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

    @PostMapping("/public/{token}/download")
    public ResponseEntity<StreamingResponseBody> downloadPublicLink(
            @PathVariable String token,
            @RequestParam(required = false) String password) throws Exception {

        FileMetadata metadata = shareLinkService.authorizePublicAccess(token, password, true);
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
