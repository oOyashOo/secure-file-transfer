package com.yashsomani.secure_file_transfer;

import com.yashsomani.secure_file_transfer.controller.LoginController;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import com.yashsomani.secure_file_transfer.security.FileSystemKeyStorageProvider;
import com.yashsomani.secure_file_transfer.security.OAuth2LoginSuccessHandler;
import com.yashsomani.secure_file_transfer.security.UserPrincipal;
import com.yashsomani.secure_file_transfer.service.AccountSecurityService;
import com.yashsomani.secure_file_transfer.service.GoogleOAuthService;
import com.yashsomani.secure_file_transfer.service.SecretEncryptionService;
import com.yashsomani.secure_file_transfer.service.TotpService;
import com.yashsomani.secure_file_transfer.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.oauth2.google.client-id=",
        "app.oauth2.google.client-secret="
})
class GoogleOAuthSignInTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private GoogleOAuthService googleOAuthService;

    @Autowired
    private OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TotpService totpService;

    @Autowired
    private SecretEncryptionService secretEncryptionService;

    @Autowired
    private AccountSecurityService accountSecurityService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    private MockMvc mockMvc;
    private final List<String> createdEmails = new ArrayList<>();

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        createdEmails.clear();
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        if (createdEmails.isEmpty()) {
            return;
        }
        transactionTemplate.executeWithoutResult(status -> {
            List<User> users = entityManager.createQuery(
                            "SELECT u FROM User u WHERE LOWER(u.email) IN :emails OR LOWER(u.email) LIKE '%@svoauth.local'",
                            User.class)
                    .setParameter("emails", createdEmails)
                    .getResultList();
            if (users.isEmpty()) {
                return;
            }
            entityManager.createQuery("DELETE FROM TwoFactorRecoveryCode rc WHERE rc.user IN :users")
                    .setParameter("users", users).executeUpdate();
            entityManager.createQuery("DELETE FROM AppNotification n WHERE n.recipient IN :users")
                    .setParameter("users", users).executeUpdate();
            entityManager.createQuery("DELETE FROM UserSession us WHERE us.user IN :users")
                    .setParameter("users", users).executeUpdate();
            entityManager.createQuery("DELETE FROM SecurityActivityLog sl WHERE sl.user IN :users")
                    .setParameter("users", users).executeUpdate();
            for (String e : createdEmails) {
                entityManager.createQuery("DELETE FROM SecurityActivityLog sl WHERE LOWER(sl.actorEmail) = LOWER(:e)")
                        .setParameter("e", e).executeUpdate();
            }
            entityManager.createQuery("DELETE FROM User u WHERE u IN :users")
                    .setParameter("users", users).executeUpdate();
        });
    }

    @Test
    void oauthStatusEndpointIsPublicAndReportsUnconfiguredWhenNoCredentialsSet() throws Exception {
        mockMvc.perform(get("/api/auth/oauth2/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleEnabled").value(false))
                .andExpect(jsonPath("$.googleLoginUrl").value("/oauth2/authorization/google"));

        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html?oauthError=not_configured"));
    }

    @Test
    void googleUserProvisioningRequiresVerifiedEmailAndPreventsSubTakeover() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = ("guser_" + suffix + "@svoauth.local").toLowerCase();
        createdEmails.add(email);

        IllegalStateException unverified = assertThrows(IllegalStateException.class, () ->
                googleOAuthService.resolveOrProvisionGoogleUser("sub-" + suffix, email, false, "Test User"));
        assertEquals("unverified_email", unverified.getMessage());

        User provisioned = googleOAuthService.resolveOrProvisionGoogleUser(
                "sub-" + suffix, email, true, "Alice Vance");
        assertNotNull(provisioned.getId());
        assertEquals("GOOGLE", provisioned.getAuthProvider());
        assertEquals("sub-" + suffix, provisioned.getGoogleSub());
        assertEquals("Alice Vance", provisioned.getDisplayName());
        assertTrue(provisioned.isEmailVerified());

        IllegalStateException mismatch = assertThrows(IllegalStateException.class, () ->
                googleOAuthService.resolveOrProvisionGoogleUser("sub-other-" + suffix, email, true, "Mallory"));
        assertEquals("google_account_mismatch", mismatch.getMessage());
    }

    @Test
    void oauthSuccessAuthenticatesUserWithEmailPrincipalAndLinksExistingLocalUser() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = ("local_" + suffix + "@svoauth.local").toLowerCase();
        createdEmails.add(email);

        userService.registerUser("localuser_" + suffix, email, "Vault@OAuth2026!");

        OAuth2AuthenticationToken token = googleAuthToken("google-sub-" + suffix, email, true, "Local User");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        oAuth2LoginSuccessHandler.onAuthenticationSuccess(request, response, token);

        assertEquals("/upload.html", response.getRedirectedUrl());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertTrue(SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof UserPrincipal);
        assertEquals(email, SecurityContextHolder.getContext().getAuthentication().getName());

        User reloaded = userRepository.findByEmail(email).orElseThrow();
        assertEquals("LOCAL,GOOGLE", reloaded.getAuthProvider());
        assertEquals("google-sub-" + suffix, reloaded.getGoogleSub());

        mockMvc.perform(get("/api/auth/me").session((MockHttpSession) request.getSession(false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void oauthSuccessRespectsTwoFactorAndAccountLockout() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = ("tfa_" + suffix + "@svoauth.local").toLowerCase();
        createdEmails.add(email);

        User user = googleOAuthService.resolveOrProvisionGoogleUser(
                "sub-2fa-" + suffix, email, true, "Two Factor User");
        String secret = totpService.generateSecret();
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret(secretEncryptionService.encryptSecret(secret));
        userRepository.save(user);

        OAuth2AuthenticationToken token = googleAuthToken("sub-2fa-" + suffix, email, true, "Two Factor User");
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        oAuth2LoginSuccessHandler.onAuthenticationSuccess(request, response, token);

        assertEquals("/login.html?oauth2fa=1", response.getRedirectedUrl());
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        MockHttpSession session = (MockHttpSession) request.getSession(false);
        assertNotNull(session);
        assertEquals(email, session.getAttribute(LoginController.PENDING_2FA_EMAIL));
        SecurityContext savedCtx = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertTrue(savedCtx == null || savedCtx.getAuthentication() == null);

        // Must be rejected on protected API before OTP verification
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().is4xxClientError());

        // Complete 2FA step using existing /api/auth/login/verify-2fa
        String validOtp = totpService.generateCurrentCode(secret);
        mockMvc.perform(post("/api/auth/login/verify-2fa")
                        .session(session)
                        .param("otp", validOtp))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Login successful")));

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        // Now verify locked user is blocked from Google sign-in
        User lockedUser = userRepository.findByEmail(email).orElseThrow();
        lockedUser.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        userRepository.save(lockedUser);

        MockHttpServletRequest lockedReq = new MockHttpServletRequest();
        MockHttpServletResponse lockedResp = new MockHttpServletResponse();
        oAuth2LoginSuccessHandler.onAuthenticationSuccess(lockedReq, lockedResp, token);
        assertEquals("/login.html?oauthError=account_locked", lockedResp.getRedirectedUrl());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void recoveryCodeAllowsLoginWhenTotpKeyUnavailableAndMasterKeyPersistsAcrossRestarts() throws Exception {
        // Master key derives deterministic TOTP encryption across ephemeral restarts
        java.nio.file.Path emptyKeysDir = java.nio.file.Files.createTempDirectory("sv-totp-test-");
        try {
            FileSystemKeyStorageProvider emptyProvider = new FileSystemKeyStorageProvider(emptyKeysDir);
            SecretEncryptionService instanceA = new SecretEncryptionService(emptyProvider, "TestMasterSecret#2026");
            SecretEncryptionService instanceB = new SecretEncryptionService(emptyProvider, "TestMasterSecret#2026");
            String cipher = instanceA.encryptSecret("JBSWY3DPEHPK3PXP");
            assertEquals("JBSWY3DPEHPK3PXP", instanceB.decryptSecret(cipher));
        } finally {
            java.nio.file.Files.deleteIfExists(emptyKeysDir);
        }

        // Recovery code still works cleanly if stored TOTP ciphertext cannot be decrypted
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = ("rec_" + suffix + "@svoauth.local").toLowerCase();
        createdEmails.add(email);

        User user = googleOAuthService.resolveOrProvisionGoogleUser(
                "sub-rec-" + suffix, email, true, "Recovery User");
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("ENC:v1:invalidCorruptedOrLostKeyCiphertext==");
        userRepository.save(user);
        List<String> codes = accountSecurityService.generateAndStoreRecoveryCodes(user);

        OAuth2AuthenticationToken token = googleAuthToken("sub-rec-" + suffix, email, true, "Recovery User");
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse resp = new MockHttpServletResponse();
        oAuth2LoginSuccessHandler.onAuthenticationSuccess(req, resp, token);
        assertEquals("/login.html?oauth2fa=1", resp.getRedirectedUrl());

        MockHttpSession session = (MockHttpSession) req.getSession(false);
        mockMvc.perform(post("/api/auth/login/verify-2fa").session(session).param("otp", "000000"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("recovery codes")));

        mockMvc.perform(post("/api/auth/login/verify-2fa").session(session).param("otp", codes.get(0)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Login successful")));
    }

    private OAuth2AuthenticationToken googleAuthToken(
            String sub,
            String email,
            boolean emailVerified,
            String name) {
        OAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of(
                        "sub", sub,
                        "email", email,
                        "email_verified", emailVerified,
                        "name", name
                ),
                "sub"
        );
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
    }
}
