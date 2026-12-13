package com.yashsomani.secure_file_transfer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.TestPropertySource;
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
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end integration tests for the public QR share link workflow and all
 * core SecureVault user journeys (folders, versioning, chunked upload, type/archive
 * filtering & pagination, trash, key rotation, notifications, analytics, and settings).
 */
@SpringBootTest
class PublicShareAndE2EFlowTest {

    private static final String STRONG_PASSWORD = "Vault@E2E2026!";

    @Autowired private WebApplicationContext context;
    @Autowired private FileRepository fileRepository;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private ObjectMapper objectMapper;
    @PersistenceContext private EntityManager entityManager;

    private MockMvc mockMvc;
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
                            "SELECT u FROM User u WHERE u.email IN :emails OR u.email LIKE '%@e2etest.local'",
                            User.class)
                    .setParameter("emails", createdEmails)
                    .getResultList();
            if (users.isEmpty()) {
                return;
            }
            List<FileMetadata> files = new ArrayList<>();
            for (User u : users) {
                files.addAll(fileRepository.findByOwnerOrderByUploadedAtDesc(u));
            }
            Path encDir = Paths.get("encrypted-uploads").toAbsolutePath().normalize();
            if (!files.isEmpty()) {
                List<com.yashsomani.secure_file_transfer.entity.FileVersion> versions = entityManager.createQuery(
                                "SELECT fv FROM FileVersion fv WHERE fv.file IN :files",
                                com.yashsomani.secure_file_transfer.entity.FileVersion.class)
                        .setParameter("files", files)
                        .getResultList();
                for (var fv : versions) {
                    try { Files.deleteIfExists(encDir.resolve(fv.getEncryptedFilename())); } catch (Exception ignored) {}
                }
                for (FileMetadata f : files) {
                    try { Files.deleteIfExists(encDir.resolve(f.getEncryptedFilename())); } catch (Exception ignored) {}
                }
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
            entityManager.createQuery("DELETE FROM SecurityActivityLog sl WHERE LOWER(sl.actorEmail) LIKE '%@e2etest.local'")
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM User u WHERE u IN :users")
                    .setParameter("users", users)
                    .executeUpdate();
        });
    }

    private String uniqueEmail(String prefix) {
        String email = prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@e2etest.local";
        createdEmails.add(email);
        return email;
    }

    private MockHttpSession registerAndLogin(String prefix) throws Exception {
        String email = uniqueEmail(prefix);
        String username = prefix + "_" + UUID.randomUUID().toString().substring(0, 8);
        String body = objectMapper.writeValueAsString(Map.of(
                "username", username,
                "email", email,
                "password", STRONG_PASSWORD
        ));
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .param("email", email)
                        .param("password", STRONG_PASSWORD))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) loginRes.getRequest().getSession(false);
    }

    private long uploadTextFile(MockHttpSession session, String name, String content) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", name, "text/plain", content.getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/upload").file(file).session(session))
                .andExpect(status().isOk());
        JsonNode list = objectMapper.readTree(
                mockMvc.perform(get("/api/files/my-files").session(session))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        return list.get(0).get("id").asLong();
    }

    @Test
    void publicQrShareAuthorizeTicketGetDownloadCapsRevokeAndMissingPayloadHandling() throws Exception {
        MockHttpSession ownerSession = registerAndLogin("qr_owner");
        String payload = "QR Public Share Verified Content\nLine 2\n";
        long fileId = uploadTextFile(ownerSession, "qr-brief.txt", payload);

        // Public HTML page is accessible anonymously
        mockMvc.perform(get("/share-link.html"))
                .andExpect(status().isOk());

        // Create NEVER-expiring password-protected QR link capped at 2 downloads
        MvcResult createRes = mockMvc.perform(post("/api/share-links/" + fileId)
                        .param("expiryPreset", "NEVER")
                        .param("permission", "DOWNLOAD")
                        .param("maxDownloads", "2")
                        .param("password", "QrPass#2026")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString());
        assertTrue(created.get("qrSvg").asText().contains("<svg"));
        String shareUrl = created.get("shareUrl").asText();
        String token = shareUrl.substring(shareUrl.indexOf("token=") + 6);

        // Public metadata returns createdAt and file metadata anonymously
        MvcResult infoRes = mockMvc.perform(get("/api/share-links/public/" + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode info = objectMapper.readTree(infoRes.getResponse().getContentAsString());
        assertEquals("qr-brief.txt", info.get("fileName").asText());
        assertNotNull(info.get("createdAt"));
        assertTrue(info.get("createdAt").asText().endsWith("Z"), "createdAt must serialize with UTC offset: " + info.get("createdAt").asText());
        assertTrue(info.get("passwordProtected").asBoolean());

        // Revoked user session on another tab must NOT block public link access
        MockHttpSession otherSession = registerAndLogin("qr_revoked");
        mockMvc.perform(post("/api/auth/logout-all").session(otherSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/share-links/public/" + token).session(otherSession))
                .andExpect(status().isOk());

        // Wrong password rejected without consuming download quota
        mockMvc.perform(post("/api/share-links/public/" + token + "/authorize")
                        .param("password", "wrong"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/share-links/public/" + token + "/download"))
                .andExpect(status().isForbidden());

        // Authorize -> single-use ticket -> native GET download with Content-Length & Content-Disposition
        MvcResult auth1 = mockMvc.perform(post("/api/share-links/public/" + token + "/authorize")
                        .param("password", "QrPass#2026"))
                .andExpect(status().isOk())
                .andReturn();
        String downloadUrl1 = objectMapper.readTree(auth1.getResponse().getContentAsString()).get("downloadUrl").asText();

        MvcResult dlAsync1 = mockMvc.perform(get(downloadUrl1))
                .andExpect(request().asyncStarted())
                .andReturn();
        MvcResult dlRes1 = mockMvc.perform(asyncDispatch(dlAsync1))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().exists(HttpHeaders.CONTENT_LENGTH))
                .andReturn();
        assertEquals(payload, dlRes1.getResponse().getContentAsString());

        // Single-use ticket cannot be replayed
        mockMvc.perform(get(downloadUrl1))
                .andExpect(status().isForbidden());

        // Preview via X-Share-Password header succeeds without incrementing downloadCount
        mockMvc.perform(get("/api/share-links/public/" + token + "/preview")
                        .header("X-Share-Password", "QrPass#2026"))
                .andExpect(status().isOk())
                .andExpect(content().string(payload));

        // Second download reaches maxDownloads=2
        MvcResult auth2 = mockMvc.perform(post("/api/share-links/public/" + token + "/authorize")
                        .param("password", "QrPass#2026"))
                .andExpect(status().isOk())
                .andReturn();
        String downloadUrl2 = objectMapper.readTree(auth2.getResponse().getContentAsString()).get("downloadUrl").asText();
        MvcResult dlAsync2 = mockMvc.perform(get(downloadUrl2))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(dlAsync2))
                .andExpect(status().isOk())
                .andExpect(content().string(payload));

        // Third attempt blocked with 410 Gone
        mockMvc.perform(post("/api/share-links/public/" + token + "/authorize")
                        .param("password", "QrPass#2026"))
                .andExpect(status().isGone());

        // Unprotected link supports direct GET download and stops immediately on revoke
        MvcResult openCreate = mockMvc.perform(post("/api/share-links/" + fileId)
                        .param("expiryPreset", "24H")
                        .param("permission", "DOWNLOAD")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode openNode = objectMapper.readTree(openCreate.getResponse().getContentAsString());
        long openLinkId = openNode.get("id").asLong();
        String openUrl = openNode.get("shareUrl").asText();
        String openToken = openUrl.substring(openUrl.indexOf("token=") + 6);

        MvcResult openAsync = mockMvc.perform(get("/api/share-links/public/" + openToken + "/download"))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(openAsync))
                .andExpect(status().isOk())
                .andExpect(content().string(payload));

        // Revoke -> 410 Gone
        mockMvc.perform(delete("/api/share-links/" + openLinkId).session(ownerSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/share-links/public/" + openToken))
                .andExpect(status().isGone());

        // Missing encrypted artifact on disk returns clean 404 (not 500) and doesn't consume quota
        MvcResult missingTestCreate = mockMvc.perform(post("/api/share-links/" + fileId)
                        .param("expiryPreset", "24H")
                        .param("maxDownloads", "1")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        String mUrl = objectMapper.readTree(missingTestCreate.getResponse().getContentAsString()).get("shareUrl").asText();
        String mToken = mUrl.substring(mUrl.indexOf("token=") + 6);
        FileMetadata meta = fileRepository.findById(fileId).orElseThrow();
        Path encFile = Paths.get("encrypted-uploads").toAbsolutePath().normalize().resolve(meta.getEncryptedFilename());
        Files.deleteIfExists(encFile);

        mockMvc.perform(post("/api/share-links/public/" + mToken + "/authorize"))
                .andExpect(status().isNotFound());
        // Quota remained intact (still 0/1, not 410)
        JsonNode mInfo = objectMapper.readTree(
                mockMvc.perform(get("/api/share-links/public/" + mToken))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        assertEquals(0, mInfo.get("downloadCount").asInt());
    }

    @Test
    void foldersVersioningChunkUploadArchiveFilterTrashKeyRotationNotificationsAndSettingsWork() throws Exception {
        MockHttpSession session = registerAndLogin("e2e_user");

        // 1. Folder create & upload into folder
        long folderId = objectMapper.readTree(
                mockMvc.perform(post("/api/folders").param("name", "Contracts").session(session))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get("id").asLong();

        byte[] zipBytes = buildMinimalZipBytes();
        MockMultipartFile zipFile = new MockMultipartFile("file", "bundle.zip", "application/zip", zipBytes);
        mockMvc.perform(multipart("/api/upload").file(zipFile).param("folderId", String.valueOf(folderId)).session(session))
                .andExpect(status().isOk());

        long txtFileId = uploadTextFile(session, "notes.txt", "Version 1 Body");

        // 2. Archive filter in My Vault returns ONLY bundle.zip with accurate totalElements=1
        JsonNode archivePage = objectMapper.readTree(
                mockMvc.perform(get("/api/files")
                                .param("type", "archive")
                                .param("page", "0")
                                .param("size", "10")
                                .session(session))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertEquals(1, archivePage.get("totalElements").asInt());
        assertEquals("bundle.zip", archivePage.get("content").get(0).get("originalFilename").asText());

        // 3. Versioning: upload v2, check history, restore v1 and verify decrypted content
        MockMultipartFile v2 = new MockMultipartFile(
                "file", "notes.txt", "text/plain", "Version 2 Body".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/files/" + txtFileId + "/versions").file(v2).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionNumber").value(2));

        JsonNode versions = objectMapper.readTree(
                mockMvc.perform(get("/api/files/" + txtFileId + "/versions").session(session))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertEquals(1, versions.size());
        long archivedV1Id = versions.get(0).get("id").asLong();

        mockMvc.perform(post("/api/files/" + txtFileId + "/versions/" + archivedV1Id + "/restore").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionNumber").value(3));

        mockMvc.perform(get("/api/files/" + txtFileId + "/preview").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("Version 1 Body"));

        // 4. Chunked upload (2 chunks) -> complete -> download verified
        byte[] part1 = "Chunk-One-Part|".getBytes(StandardCharsets.UTF_8);
        byte[] part2 = "Chunk-Two-Part".getBytes(StandardCharsets.UTF_8);
        long totalChunkSize = part1.length + part2.length;

        String uploadId = objectMapper.readTree(
                mockMvc.perform(post("/api/upload/chunk/init")
                                .param("filename", "chunked.txt")
                                .param("contentType", "text/plain")
                                .param("totalSize", String.valueOf(totalChunkSize))
                                .param("totalChunks", "2")
                                .session(session))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get("uploadId").asText();

        mockMvc.perform(multipart("/api/upload/chunk/" + uploadId)
                        .file(new MockMultipartFile("file", "chunked.txt", "application/octet-stream", part1))
                        .param("chunkIndex", "0")
                        .session(session))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/upload/chunk/" + uploadId)
                        .file(new MockMultipartFile("file", "chunked.txt", "application/octet-stream", part2))
                        .param("chunkIndex", "1")
                        .session(session))
                .andExpect(status().isOk());

        long chunkFileId = objectMapper.readTree(
                mockMvc.perform(post("/api/upload/chunk/" + uploadId + "/complete").session(session))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get("id").asLong();

        mockMvc.perform(get("/api/files/" + chunkFileId + "/preview").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("Chunk-One-Part|Chunk-Two-Part"));

        // 5. Key rotation preserves decryption for existing files
        mockMvc.perform(post("/api/security/keys/rotate").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rotatedFilesCount").isNumber());
        mockMvc.perform(get("/api/files/" + chunkFileId + "/preview").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("Chunk-One-Part|Chunk-Two-Part"));

        // 6. Trash -> Restore -> Permanent delete
        mockMvc.perform(delete("/api/files/" + chunkFileId).param("permanent", "false").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/files/" + chunkFileId + "/restore").session(session))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/files/" + chunkFileId).param("permanent", "true").session(session))
                .andExpect(status().isOk());

        // 7. Analytics & Notifications & Profile/Settings
        mockMvc.perform(get("/api/analytics/storage").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encryptedFilesCount").value(2));

        mockMvc.perform(get("/api/notifications/unread-count").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").isNumber());

        mockMvc.perform(put("/api/auth/profile")
                        .param("displayName", "E2E Tester")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("E2E Tester"));
    }

    private byte[] buildMinimalZipBytes() throws Exception {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(baos)) {
            zos.putNextEntry(new java.util.zip.ZipEntry("hello.txt"));
            zos.write("zip-content".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return baos.toByteArray();
    }

    @Nested
    @SpringBootTest
    @TestPropertySource(properties = "app.public-base-url=https://vault.example.com/")
    class ConfiguredPublicBaseUrlTest {

        @Autowired private WebApplicationContext nestedContext;
        @Autowired private ObjectMapper nestedMapper;

        @Test
        void shareUrlUsesConfiguredPublicBaseUrlInsteadOfRequestHost() throws Exception {
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(nestedContext)
                    .apply(SecurityMockMvcConfigurers.springSecurity())
                    .build();

            String email = "baseurl." + UUID.randomUUID().toString().substring(0, 8) + "@e2etest.local";
            createdEmails.add(email);
            mvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(nestedMapper.writeValueAsString(Map.of(
                                    "username", "bu_" + UUID.randomUUID().toString().substring(0, 8),
                                    "email", email,
                                    "password", STRONG_PASSWORD))))
                    .andExpect(status().isCreated());
            MockHttpSession session = (MockHttpSession) mvc.perform(post("/api/auth/login")
                            .param("email", email)
                            .param("password", STRONG_PASSWORD))
                    .andExpect(status().isOk())
                    .andReturn().getRequest().getSession(false);

            MockMultipartFile f = new MockMultipartFile(
                    "file", "pub.txt", "text/plain", "Public URL Test".getBytes(StandardCharsets.UTF_8));
            mvc.perform(multipart("/api/upload").file(f).session(session))
                    .andExpect(status().isOk());
            long fileId = nestedMapper.readTree(
                    mvc.perform(get("/api/files/my-files").session(session))
                            .andExpect(status().isOk())
                            .andReturn().getResponse().getContentAsString()
            ).get(0).get("id").asLong();

            MvcResult linkRes = mvc.perform(post("/api/share-links/" + fileId)
                            .param("expiryPreset", "1H")
                            .session(session))
                    .andExpect(status().isOk())
                    .andReturn();
            String url = nestedMapper.readTree(linkRes.getResponse().getContentAsString()).get("shareUrl").asText();
            assertTrue(url.startsWith("https://vault.example.com/share-link.html?token="), "Got URL: " + url);
        }
    }
}
