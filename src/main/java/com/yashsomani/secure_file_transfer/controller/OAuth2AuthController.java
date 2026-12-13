package com.yashsomani.secure_file_transfer.controller;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/**
 * Exposes OAuth2 provider availability for the Sign In UI and handles fallback
 * gracefully when Google OAuth client credentials are not yet configured.
 */
@Controller
public class OAuth2AuthController {

    private final ObjectProvider<ClientRegistrationRepository> clientRegistrations;

    public OAuth2AuthController(ObjectProvider<ClientRegistrationRepository> clientRegistrations) {
        this.clientRegistrations = clientRegistrations;
    }

    @GetMapping("/api/auth/oauth2/status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getOAuthStatus() {
        boolean googleEnabled = isGoogleEnabled();
        return ResponseEntity.ok(Map.of(
                "googleEnabled", googleEnabled,
                "googleLoginUrl", "/oauth2/authorization/google"
        ));
    }

    /**
     * Only reached when {@code oauth2Login} filter chain is inactive (i.e. Google
     * credentials are not configured); otherwise Spring Security's redirect filter
     * handles {@code /oauth2/authorization/google} directly.
     */
    @GetMapping("/oauth2/authorization/google")
    public String fallbackUnconfiguredGoogleRedirect() {
        return "redirect:/login.html?oauthError=not_configured";
    }

    private boolean isGoogleEnabled() {
        ClientRegistrationRepository repo = clientRegistrations.getIfAvailable();
        return repo != null && repo.findByRegistrationId("google") != null;
    }
}
