package com.yashsomani.secure_file_transfer.storage;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.yashsomani.secure_file_transfer.EncryptionResult;
import com.yashsomani.secure_file_transfer.FileEncryptionService;
import com.yashsomani.secure_file_transfer.security.FileSystemKeyStorageProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies S3-compatible / Cloudflare R2 SigV4 object storage and deterministic
 * master-key KEK recovery across simulated ephemeral server restarts.
 */
class S3CompatibleObjectStorageTest {

    @TempDir Path keyDirBeforeRestart;
    @TempDir Path keyDirAfterRestart;
    @TempDir Path keyDirAfterRotationRestart;
    @TempDir Path localFallbackDir;

    private HttpServer mockS3Server;
    private final Map<String, byte[]> remoteObjects = new ConcurrentHashMap<>();
    private final Map<String, String> lastAuthHeaders = new ConcurrentHashMap<>();
    private int port;

    @BeforeEach
    void startMockS3() throws IOException {
        remoteObjects.clear();
        lastAuthHeaders.clear();
        mockS3Server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        port = mockS3Server.getAddress().getPort();
        mockS3Server.createContext("/", this::handleS3Request);
        mockS3Server.start();
    }

    @AfterEach
    void stopMockS3() {
        if (mockS3Server != null) {
            mockS3Server.stop(0);
        }
    }

    private void handleS3Request(HttpExchange ex) throws IOException {
        String key = ex.getRequestURI().getRawPath();
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        String shaHeader = ex.getRequestHeaders().getFirst("x-amz-content-sha256");
        if (auth == null || !auth.startsWith("AWS4-HMAC-SHA256 ") || !"UNSIGNED-PAYLOAD".equals(shaHeader)) {
            ex.sendResponseHeaders(403, -1);
            ex.close();
            return;
        }
        lastAuthHeaders.put(ex.getRequestMethod(), auth);

        switch (ex.getRequestMethod()) {
            case "PUT" -> {
                byte[] body = ex.getRequestBody().readAllBytes();
                remoteObjects.put(key, body);
                ex.sendResponseHeaders(200, -1);
            }
            case "HEAD" -> {
                byte[] existing = remoteObjects.get(key);
                if (existing == null) {
                    ex.sendResponseHeaders(404, -1);
                } else {
                    ex.getResponseHeaders().add("Content-Length", String.valueOf(existing.length));
                    ex.sendResponseHeaders(200, -1);
                }
            }
            case "GET" -> {
                byte[] existing = remoteObjects.get(key);
                if (existing == null) {
                    ex.sendResponseHeaders(404, -1);
                } else {
                    ex.sendResponseHeaders(200, existing.length);
                    ex.getResponseBody().write(existing);
                }
            }
            case "DELETE" -> {
                remoteObjects.remove(key);
                ex.sendResponseHeaders(204, -1);
            }
            default -> ex.sendResponseHeaders(405, -1);
        }
        ex.close();
    }

    @Test
    void s3ObjectStorageAndMasterKeyKekSurviveSimulatedServerRestartAndKeyRotation() throws Exception {
        String masterKey = "SuperStrongRenderMasterSecret#2026!";
        S3CompatibleObjectStorage storage = new S3CompatibleObjectStorage(
                "http://127.0.0.1:" + port,
                "securevault-bucket",
                "auto",
                "test-access-key",
                "test-secret-key",
                "encrypted-uploads/",
                new LocalFileSystemObjectStorage(localFallbackDir)
        );

        byte[] payload = "PDF & Binary Payload Protected in R2".getBytes(StandardCharsets.UTF_8);
        String trickyName = "GATE_CSE_2027_COA_Complete_Notes_Hinglish (1).pdf";
        MockMultipartFile file = new MockMultipartFile("file", trickyName, "application/pdf", payload);

        // 1. Upload & encrypt on Container #1
        FileEncryptionService beforeRestart = new FileEncryptionService(
                new FileSystemKeyStorageProvider(keyDirBeforeRestart, masterKey), storage);
        EncryptionResult enc = beforeRestart.encryptFile(file);

        assertEquals(1, remoteObjects.size());
        assertTrue(lastAuthHeaders.get("PUT").contains("auto/s3/aws4_request"));
        Path localStaged = Paths.get("encrypted-uploads").toAbsolutePath().normalize()
                .resolve(enc.encryptedFilename());
        assertFalse(Files.exists(localStaged), "Remote storage mode should clean up local encrypted staging copy");

        // 2. Simulate Render container wipe/restart (brand new empty key directory, same masterKey + R2 storage)
        FileEncryptionService afterRestart = new FileEncryptionService(
                new FileSystemKeyStorageProvider(keyDirAfterRestart, masterKey), storage);

        assertDoesNotThrow(() -> afterRestart.verifyArtifactAvailable(enc.encryptedFilename(), enc.keyVersion()));

        ByteArrayOutputStream decrypted = new ByteArrayOutputStream();
        afterRestart.decryptFileToStream(enc.encryptedFilename(), enc.keyVersion(), enc.wrappedDataKey(), decrypted);
        assertArrayEquals(payload, decrypted.toByteArray());

        // 3. Rotate KEK to kek-v4, simulate another container restart, verify decryption STILL works
        String nextKek = afterRestart.createNextKekVersion();
        assertEquals("kek-v4", nextKek);
        String rewrapped = afterRestart.rewrapDataKey(enc.keyVersion(), enc.wrappedDataKey(), nextKek);

        FileEncryptionService afterRotationRestart = new FileEncryptionService(
                new FileSystemKeyStorageProvider(keyDirAfterRotationRestart, masterKey), storage);
        ByteArrayOutputStream decryptedRotated = new ByteArrayOutputStream();
        afterRotationRestart.decryptFileToStream(enc.encryptedFilename(), nextKek, rewrapped, decryptedRotated);
        assertArrayEquals(payload, decryptedRotated.toByteArray());

        // 4. Delete removes remote object from S3/R2
        afterRotationRestart.deleteStoredFiles(enc.encryptedFilename());
        assertTrue(remoteObjects.isEmpty());
        assertThrows(java.util.NoSuchElementException.class, () ->
                afterRotationRestart.verifyArtifactAvailable(enc.encryptedFilename(), nextKek));
    }
}
