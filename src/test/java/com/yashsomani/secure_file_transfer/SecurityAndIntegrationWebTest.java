package com.yashsomani.secure_file_transfer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.service.TotpService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full-stack MockMvc security & integration tests running against the real
 * Spring Security filter chain, controllers, services, encryption layer, and JPA persistence.
 * Creates isolated UUID-scoped synthetic users per test and cleans up strictly those synthetic records.
 */
@SpringBootTest
class SecurityAndIntegrationWebTest {

    private static final String STRONG_PASSWORD = "Vault@Test2026!";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private FileRepository fileRepository;

    @Autowired
    private com.yashsomani.secure_file_transfer.repository.UserRepository userRepository;

    @Autowired
    private TotpService totpService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    private final List<String> createdEmails = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        createdEmails.clear();
    }

    @AfterEach
    void cleanUpSyntheticData() {
        if (createdEmails.isEmpty()) {
            return;
        }
        transactionTemplate.executeWithoutResult(status -> {
            List<User> users = entityManager.createQuery(
                            "SELECT u FROM User u WHERE u.email IN :emails OR u.email LIKE '%@svtest.local'",
                            User.class)
                    .setParameter("emails", createdEmails.isEmpty() ? List.of("") : createdEmails)
                    .getResultList();
            if (users.isEmpty()) {
                return;
            }
            List<FileMetadata> files = new ArrayList<>();
            for (User u : users) {
                files.addAll(fileRepository.findByOwnerOrderByUploadedAtDesc(u));
            }
            for (FileMetadata f : files) {
                try {
                    Path encPath = Paths.get("encrypted-uploads").toAbsolutePath().normalize()
                            .resolve(f.getEncryptedFilename());
                    Files.deleteIfExists(encPath);
                } catch (Exception ignored) {
                }
            }
            if (!files.isEmpty()) {
                entityManager.createQuery("DELETE FROM ShareLink sl WHERE sl.owner IN :users OR sl.file IN :files")
                        .setParameter("users", users)
                        .setParameter("files", files)
                        .executeUpdate();
                entityManager.createQuery("DELETE FROM FileVersion fv WHERE fv.file IN :files")
                        .setParameter("files", files)
                        .executeUpdate();
            } else {
                entityManager.createQuery("DELETE FROM ShareLink sl WHERE sl.owner IN :users")
                        .setParameter("users", users)
                        .executeUpdate();
            }
            entityManager.createQuery("DELETE FROM FileShare fs WHERE fs.sender IN :users OR fs.recipient IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM ChunkUploadSession c WHERE c.owner IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM FileMetadata f WHERE f.owner IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM Folder fl WHERE fl.owner IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM AppNotification n WHERE n.recipient IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM FriendRequest fr WHERE fr.sender IN :users OR fr.recipient IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM VerificationToken vt WHERE vt.user IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM TwoFactorRecoveryCode rc WHERE rc.user IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM UserSession us WHERE us.user IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM SecurityActivityLog sl WHERE sl.user IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
            for (String email : createdEmails) {
                entityManager.createQuery("DELETE FROM SecurityActivityLog sl WHERE LOWER(sl.actorEmail) = LOWER(:e)")
                        .setParameter("e", email)
                        .executeUpdate();
            }
            entityManager.createQuery("DELETE FROM SecurityActivityLog sl WHERE LOWER(sl.actorEmail) LIKE '%@svtest.local'")
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM User u WHERE u IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
        });
    }

    private String uniqueEmail(String prefix) {
        String email = prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@svtest.local";
        createdEmails.add(email);
        return email;
    }

    private String uniqueUsername(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void registerUser(String username, String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(java.util.Map.of(
                "username", username,
                "email", email,
                "password", password
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("Registration successful")));
    }

    private MockHttpSession loginUser(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .param("email", email)
                        .param("password", password))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void registrationRejectsWeakPasswordAndDuplicateEmail() throws Exception {
        String email = uniqueEmail("reg");
        String user = uniqueUsername("reg");

        // Weak password rejected
        String weakBody = objectMapper.writeValueAsString(java.util.Map.of(
                "username", user,
                "email", email,
                "password", "weakpass"
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(weakBody))
                .andExpect(status().isBadRequest());

        // Valid registration
        registerUser(user, email, STRONG_PASSWORD);

        // Duplicate email rejected
        String dupBody = objectMapper.writeValueAsString(java.util.Map.of(
                "username", uniqueUsername("regdup"),
                "email", email,
                "password", STRONG_PASSWORD
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dupBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticatedUploadDownloadPreviewAndTamperedCiphertextRejected() throws Exception {
        String email = uniqueEmail("crypto");
        registerUser(uniqueUsername("crypto"), email, STRONG_PASSWORD);
        MockHttpSession session = loginUser(email, STRONG_PASSWORD);

        byte[] content = "Confidential Quarter Report\nLine 2\n".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "quarter-report.txt", "text/plain", content);

        mockMvc.perform(multipart("/api/upload")
                        .file(file)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Encrypted filename")));

        JsonNode uploadedList = objectMapper.readTree(
                mockMvc.perform(get("/api/files/my-files").session(session))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        JsonNode uploaded = uploadedList.get(0);
        long fileId = uploaded.get("id").asLong();
        assertEquals("quarter-report.txt", uploaded.get("originalFilename").asText());

        // Download & verify byte-for-byte plaintext (StreamingResponseBody uses async dispatch)
        MvcResult dlAsync = mockMvc.perform(post("/api/files/" + fileId + "/download").session(session))
                .andExpect(request().asyncStarted())
                .andReturn();
        MvcResult dlRes = mockMvc.perform(asyncDispatch(dlAsync))
                .andExpect(status().isOk())
                .andReturn();
        assertArrayEquals(content, dlRes.getResponse().getContentAsByteArray());

        // Preview returns inline text safely
        mockMvc.perform(get("/api/files/" + fileId + "/preview").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Confidential Quarter Report")));

        // Tamper stored ciphertext on disk and verify GCM integrity failure rejects request
        FileMetadata meta = fileRepository.findById(fileId).orElseThrow();
        Path encPath = Paths.get("encrypted-uploads").toAbsolutePath().normalize()
                .resolve(meta.getEncryptedFilename());
        byte[] tampered = Files.readAllBytes(encPath);
        tampered[tampered.length - 1] ^= 0xFF;
        Files.write(encPath, tampered);

        mockMvc.perform(post("/api/files/" + fileId + "/download").session(session))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void pathTraversalUploadAndCrossUserIdorAreBlocked() throws Exception {
        String aliceEmail = uniqueEmail("alice");
        String bobEmail = uniqueEmail("bob");
        registerUser(uniqueUsername("alice"), aliceEmail, STRONG_PASSWORD);
        registerUser(uniqueUsername("bob"), bobEmail, STRONG_PASSWORD);

        MockHttpSession aliceSession = loginUser(aliceEmail, STRONG_PASSWORD);
        MockHttpSession bobSession = loginUser(bobEmail, STRONG_PASSWORD);

        // Path traversal rejected
        MockMultipartFile malicious = new MockMultipartFile(
                "file", "../../etc/passwd.txt", "text/plain", "bad".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/upload")
                        .file(malicious)
                        .session(aliceSession))
                .andExpect(status().isBadRequest());

        // Alice uploads legitimate file
        MockMultipartFile legit = new MockMultipartFile(
                "file", "alice-secret.txt", "text/plain", "Alice Private Key".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/upload").file(legit).session(aliceSession))
                .andExpect(status().isOk());
        long aliceFileId = objectMapper.readTree(
                mockMvc.perform(get("/api/files/my-files").session(aliceSession))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get(0).get("id").asLong();

        // Bob attempts IDOR download, preview, delete, share, timeline, versions -> all blocked
        mockMvc.perform(post("/api/files/" + aliceFileId + "/download").session(bobSession))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(get("/api/files/" + aliceFileId + "/preview").session(bobSession))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(delete("/api/files/" + aliceFileId).session(bobSession))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(get("/api/files/" + aliceFileId + "/timeline").session(bobSession))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(get("/api/files/" + aliceFileId + "/versions").session(bobSession))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(post("/api/shares/" + aliceFileId)
                        .param("recipientEmail", bobEmail)
                        .session(bobSession))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void twoFactorSetupLoginChallengeRecoveryCodeAndSessionRevocationWork() throws Exception {
        String email = uniqueEmail("tfa");
        registerUser(uniqueUsername("tfa"), email, STRONG_PASSWORD);
        MockHttpSession session1 = loginUser(email, STRONG_PASSWORD);

        // Setup 2FA
        MvcResult setupRes = mockMvc.perform(post("/api/auth/2fa/setup").session(session1))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode setupJson = objectMapper.readTree(setupRes.getResponse().getContentAsString());
        String rawSecret = setupJson.get("secret").asText();
        assertTrue(setupJson.get("qrSvg").asText().contains("<svg"));

        // Enable 2FA using live TOTP code
        String validOtp = totpService.generateCurrentCode(rawSecret);
        MvcResult enableRes = mockMvc.perform(post("/api/auth/2fa/enable")
                        .param("otp", validOtp)
                        .session(session1))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode enableJson = objectMapper.readTree(enableRes.getResponse().getContentAsString());
        assertTrue(enableJson.get("enabled").asBoolean());
        String recoveryCode = enableJson.get("recoveryCodes").get(0).asText();
        assertFalse(recoveryCode.isBlank());

        // Second login triggers 202 2FA challenge
        MvcResult challengeRes = mockMvc.perform(post("/api/auth/login")
                        .param("email", email)
                        .param("password", STRONG_PASSWORD))
                .andExpect(status().isAccepted())
                .andReturn();
        MockHttpSession session2 = (MockHttpSession) challengeRes.getRequest().getSession(false);

        // Unverified pending 2FA session cannot access /api/files (401 or 403)
        mockMvc.perform(get("/api/files/my-files").session(session2))
                .andExpect(status().is4xxClientError());

        // Complete 2FA challenge with single-use recovery code
        mockMvc.perform(post("/api/auth/login/verify-2fa")
                        .param("otp", recoveryCode)
                        .session(session2))
                .andExpect(status().isOk());

        // Verified session2 accesses API cleanly and lists both sessions
        MvcResult sessionsRes = mockMvc.perform(get("/api/auth/sessions").session(session2))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode sessions = objectMapper.readTree(sessionsRes.getResponse().getContentAsString());
        assertTrue(sessions.size() >= 2);

        // Find session1 ID (not current on session2) and revoke it
        long otherSessionId = -1;
        for (JsonNode s : sessions) {
            if (!s.get("current").asBoolean()) {
                otherSessionId = s.get("id").asLong();
                break;
            }
        }
        assertTrue(otherSessionId > 0);

        mockMvc.perform(delete("/api/auth/sessions/" + otherSessionId).session(session2))
                .andExpect(status().isOk());

        // Revoked session1 is now rejected on protected API call
        mockMvc.perform(get("/api/files/my-files").session(session1))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void friendLifecycleAndPublicShareLinkPermissionsAndLimitsWork() throws Exception {
        String aliceEmail = uniqueEmail("share_a");
        String bobEmail = uniqueEmail("share_b");
        registerUser(uniqueUsername("sharea"), aliceEmail, STRONG_PASSWORD);
        registerUser(uniqueUsername("shareb"), bobEmail, STRONG_PASSWORD);

        MockHttpSession aliceSession = loginUser(aliceEmail, STRONG_PASSWORD);
        MockHttpSession bobSession = loginUser(bobEmail, STRONG_PASSWORD);

        // Alice uploads file
        MockMultipartFile file = new MockMultipartFile(
                "file", "shared-doc.txt", "text/plain", "Hello Friend Share".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/upload").file(file).session(aliceSession))
                .andExpect(status().isOk());
        long fileId = objectMapper.readTree(
                mockMvc.perform(get("/api/files/my-files").session(aliceSession))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get(0).get("id").asLong();

        // Friends-only share before friendship fails
        mockMvc.perform(post("/api/shares/" + fileId)
                        .param("recipientEmail", bobEmail)
                        .param("friendsOnly", "true")
                        .session(aliceSession))
                .andExpect(status().isBadRequest());

        // Friend request -> Accept -> Paged friends
        long reqId = objectMapper.readTree(
                mockMvc.perform(post("/api/friends/requests")
                                .param("recipientEmail", bobEmail)
                                .session(aliceSession))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get("id").asLong();

        mockMvc.perform(post("/api/friends/requests/" + reqId + "/accept").session(bobSession))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/friends/paged").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(bobEmail)));

        // Friends-only VIEW_ONLY share succeeds; Bob can preview but NOT download
        long shareId = objectMapper.readTree(
                mockMvc.perform(post("/api/shares/" + fileId)
                                .param("recipientEmail", bobEmail)
                                .param("permission", "VIEW_ONLY")
                                .param("friendsOnly", "true")
                                .session(aliceSession))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get("shareId").asLong();

        // Bob can preview via share-scoped endpoint but CANNOT download (VIEW_ONLY), and cannot hit raw file ID
        mockMvc.perform(get("/api/files/shares/" + shareId + "/preview").session(bobSession))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello Friend Share"));
        mockMvc.perform(post("/api/files/shares/" + shareId + "/download").session(bobSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/files/" + fileId + "/download").session(bobSession))
                .andExpect(status().isNotFound());

        // Revoke share -> Bob loses preview too
        mockMvc.perform(delete("/api/shares/" + shareId).session(aliceSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/files/shares/" + shareId + "/preview").session(bobSession))
                .andExpect(status().is4xxClientError());

        // Password-protected QR public link with maxDownloads = 1
        MvcResult linkRes = mockMvc.perform(post("/api/share-links/" + fileId)
                        .param("expiryPreset", "1H")
                        .param("permission", "DOWNLOAD")
                        .param("maxDownloads", "1")
                        .param("password", "LinkSecret99!")
                        .session(aliceSession))
                .andExpect(status().isOk())
                .andReturn();
        String shareUrl = objectMapper.readTree(linkRes.getResponse().getContentAsString()).get("shareUrl").asText();
        String token = shareUrl.substring(shareUrl.indexOf("token=") + 6);

        // Wrong password rejected
        mockMvc.perform(post("/api/share-links/public/" + token + "/download")
                        .param("password", "wrong"))
                .andExpect(status().isForbidden());

        // Correct password succeeds once
        MvcResult pubAsync = mockMvc.perform(post("/api/share-links/public/" + token + "/download")
                        .param("password", "LinkSecret99!"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(pubAsync))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello Friend Share"));

        // Second download rejected because maxDownloads = 1 exhausted
        mockMvc.perform(post("/api/share-links/public/" + token + "/download")
                        .param("password", "LinkSecret99!"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void loginRateLimiterAndAccountLockoutEnforced() throws Exception {
        String email = uniqueEmail("lock");
        registerUser(uniqueUsername("lock"), email, STRONG_PASSWORD);

        // 5 failed attempts lock the account, subsequent attempt returns 423 or 429
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .param("email", email)
                            .param("password", "WrongPass123!"))
                    .andExpect(status().isBadRequest());
        }

        MvcResult blocked = mockMvc.perform(post("/api/auth/login")
                        .param("email", email)
                        .param("password", STRONG_PASSWORD))
                .andReturn();
        int code = blocked.getResponse().getStatus();
        assertTrue(code == 423 || code == 429, "Expected 423 Locked or 429 Too Many Requests, got " + code);
    }
}
