package com.yashsomani.secure_file_transfer.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TotpServiceTest {

    private final TotpService totpService = new TotpService();

    @Test
    void shouldGenerateValidSecretAndVerifyCurrentCode() {
        String secret = totpService.generateSecret();
        assertNotNull(secret);
        assertEquals(32, secret.length());

        String code = totpService.generateCurrentCode(secret);
        assertTrue(code.matches("\\d{6}"));
        assertTrue(totpService.verifyCode(secret, code));
    }

    @Test
    void shouldRejectInvalidCodes() {
        String secret = totpService.generateSecret();
        assertFalse(totpService.verifyCode(secret, null));
        assertFalse(totpService.verifyCode(secret, ""));
        assertFalse(totpService.verifyCode(secret, "abcdef"));
        assertFalse(totpService.verifyCode(secret, "12345"));
    }

    @Test
    void shouldBuildOtpAuthUri() {
        String uri = totpService.buildOtpAuthUri("SecureVault", "alice@example.com", "JBSWY3DPEHPK3PXP");
        assertTrue(uri.startsWith("otpauth://totp/"));
        assertTrue(uri.contains("secret=JBSWY3DPEHPK3PXP"));
        assertTrue(uri.contains("issuer=SecureVault"));
    }
}
