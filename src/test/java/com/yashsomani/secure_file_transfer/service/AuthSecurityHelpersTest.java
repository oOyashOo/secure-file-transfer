package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.security.FileSystemKeyStorageProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AuthSecurityHelpersTest {

    @TempDir
    Path tempDir;

    @Test
    void secretEncryptionRoundTripsAndSupportsLegacyPlaintext() {
        SecretEncryptionService service =
                new SecretEncryptionService(new FileSystemKeyStorageProvider(tempDir));

        String raw = "JBSWY3DPEHPK3PXP";
        String encrypted = service.encryptSecret(raw);
        assertNotNull(encrypted);
        assertTrue(encrypted.startsWith("ENC:v1:"));
        assertNotEquals(raw, encrypted);
        assertEquals(raw, service.decryptSecret(encrypted));
        assertEquals(raw, service.decryptSecret(raw));
    }

    @Test
    void qrCodeServiceGeneratesValidSvgWithoutAwt() {
        QrCodeService qr = new QrCodeService();
        String svg = qr.generateQrSvg("otpauth://totp/SecureVault:test@example.com?secret=JBSWY3DPEHPK3PXP", 180);
        assertTrue(svg.startsWith("<svg "));
        assertTrue(svg.contains("</svg>"));
        assertTrue(svg.contains("<path "));
    }

    @Test
    void rateLimiterBlocksAfterThresholdAndResets() {
        LoginRateLimiterService limiter = new LoginRateLimiterService(3);
        String key = "127.0.0.1|user@example.com";
        assertFalse(limiter.isRateLimited(key));
        limiter.recordAttempt(key);
        limiter.recordAttempt(key);
        assertFalse(limiter.isRateLimited(key));
        limiter.recordAttempt(key);
        assertTrue(limiter.isRateLimited(key));
        limiter.resetAttempts(key);
        assertFalse(limiter.isRateLimited(key));
    }
}
