package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.security.KeyStorageProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts sensitive short-form secrets (such as TOTP shared secrets) at rest
 * using AES-256-GCM before storing them in the database.
 */
@Service
public class SecretEncryptionService {

    private static final String KEY_VERSION = "totp-kek";
    private static final String PREFIX = "ENC:v1:";
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final KeyStorageProvider keyStorageProvider;
    private final String masterKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public SecretEncryptionService(KeyStorageProvider keyStorageProvider) {
        this(keyStorageProvider, "");
    }

    @Autowired
    public SecretEncryptionService(
            KeyStorageProvider keyStorageProvider,
            @Value("${app.encryption.master-key:}") String masterKey) {
        this.keyStorageProvider = keyStorageProvider;
        this.masterKey = masterKey == null ? "" : masterKey.trim();
    }

    public String encryptSecret(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return null;
        }
        try {
            SecretKey key = loadOrCreateTotpKey();
            byte[] nonce = new byte[NONCE_LENGTH];
            secureRandom.nextBytes(nonce);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] cipherBytes = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            byte[] combined = new byte[nonce.length + cipherBytes.length];
            System.arraycopy(nonce, 0, combined, 0, nonce.length);
            System.arraycopy(cipherBytes, 0, combined, nonce.length, cipherBytes.length);

            return PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encrypt secret", e);
        }
    }

    public String decryptSecret(String storedValue) {
        if (storedValue == null || storedValue.isBlank()) {
            return null;
        }
        // Backward compatibility for any legacy unencrypted Base32 secret
        if (!storedValue.startsWith(PREFIX)) {
            return storedValue;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(storedValue.substring(PREFIX.length()));
            if (combined.length <= NONCE_LENGTH) {
                throw new IllegalStateException("Corrupted encrypted secret");
            }
            byte[] nonce = new byte[NONCE_LENGTH];
            byte[] cipherBytes = new byte[combined.length - NONCE_LENGTH];
            System.arraycopy(combined, 0, nonce, 0, NONCE_LENGTH);
            System.arraycopy(combined, NONCE_LENGTH, cipherBytes, 0, cipherBytes.length);

            SecretKey key = loadTotpKeyForDecrypt();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            byte[] plaintext = cipher.doFinal(cipherBytes);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decrypt secret", e);
        }
    }

    private SecretKey loadTotpKeyForDecrypt() throws Exception {
        if (keyStorageProvider.keyExists(KEY_VERSION)) {
            return keyStorageProvider.loadKey(KEY_VERSION);
        }
        SecretKey envKey = deriveEnvMasterKeyIfConfigured();
        if (envKey != null) {
            return envKey;
        }
        return keyStorageProvider.loadKey(KEY_VERSION);
    }

    private SecretKey loadOrCreateTotpKey() throws Exception {
        if (keyStorageProvider.keyExists(KEY_VERSION)) {
            return keyStorageProvider.loadKey(KEY_VERSION);
        }
        SecretKey envKey = deriveEnvMasterKeyIfConfigured();
        if (envKey != null) {
            return envKey;
        }
        KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
        keyGenerator.init(256);
        SecretKey key = keyGenerator.generateKey();
        try {
            keyStorageProvider.storeKey(KEY_VERSION, key);
            return key;
        } catch (FileAlreadyExistsException e) {
            return keyStorageProvider.loadKey(KEY_VERSION);
        }
    }

    private SecretKey deriveEnvMasterKeyIfConfigured() throws Exception {
        if (masterKey.isEmpty() || masterKey.startsWith("CHANGE_ME")) {
            return null;
        }
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        byte[] derived = sha256.digest(("SecureVault:totp-kek:" + masterKey).getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(derived, "AES");
    }
}
