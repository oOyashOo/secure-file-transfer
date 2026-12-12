package com.yashsomani.secure_file_transfer;

import com.yashsomani.secure_file_transfer.security.FileSystemKeyStorageProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.crypto.AEADBadTagException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

class EnvelopeEncryptionTest {

    @TempDir
    Path keyDirectory;

    @Test
    void envelopeEncryptionUsesUniqueDeksAndSupportsKeyRotation() throws Exception {
        byte[] content = "Confidential Enterprise Document Payload".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile f1 = new MockMultipartFile("file", "secret1.txt", "text/plain", content);
        MockMultipartFile f2 = new MockMultipartFile("file", "secret2.txt", "text/plain", content);

        FileEncryptionService service =
                new FileEncryptionService(new FileSystemKeyStorageProvider(keyDirectory));

        EncryptionResult r1 = service.encryptFile(f1);
        EncryptionResult r2 = service.encryptFile(f2);

        Path p1 = Paths.get("encrypted-uploads").toAbsolutePath().normalize().resolve(r1.encryptedFilename());
        Path p2 = Paths.get("encrypted-uploads").toAbsolutePath().normalize().resolve(r2.encryptedFilename());

        try {
            assertEquals(FileEncryptionService.ENVELOPE_SCHEME, r1.encryptionScheme());
            assertEquals("kek-v3", r1.keyVersion());
            assertNotNull(r1.wrappedDataKey());
            assertNotEquals(r1.wrappedDataKey(), r2.wrappedDataKey());

            // Decrypt under kek-v3
            ByteArrayOutputStream out1 = new ByteArrayOutputStream();
            service.decryptFileToStream(r1.encryptedFilename(), r1.keyVersion(), r1.wrappedDataKey(), out1);
            assertArrayEquals(content, out1.toByteArray());

            // Rotate KEK to kek-v4 and re-wrap DEK without re-encrypting the file
            String nextKek = service.createNextKekVersion();
            assertEquals("kek-v4", nextKek);
            String rotatedWrapped = service.rewrapDataKey(r1.keyVersion(), r1.wrappedDataKey(), nextKek);
            assertNotEquals(r1.wrappedDataKey(), rotatedWrapped);

            ByteArrayOutputStream outRotated = new ByteArrayOutputStream();
            service.decryptFileToStream(r1.encryptedFilename(), nextKek, rotatedWrapped, outRotated);
            assertArrayEquals(content, outRotated.toByteArray());

            // Tampering with ciphertext must fail GCM authentication
            byte[] encBytes = Files.readAllBytes(p1);
            encBytes[encBytes.length - 1] ^= 0x01;
            Files.write(p1, encBytes);
            assertThrows(AEADBadTagException.class, () ->
                    service.decryptFileToStream(
                            r1.encryptedFilename(), nextKek, rotatedWrapped, new ByteArrayOutputStream()));
        } finally {
            Files.deleteIfExists(p1);
            Files.deleteIfExists(p2);
        }
    }
}
