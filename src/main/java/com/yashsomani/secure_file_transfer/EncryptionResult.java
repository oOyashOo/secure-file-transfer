package com.yashsomani.secure_file_transfer;

public record EncryptionResult(
        String encryptedFilename,
        String keyVersion,
        String wrappedDataKey,
        String encryptionScheme
) {
    public EncryptionResult(String encryptedFilename, String keyVersion) {
        this(encryptedFilename, keyVersion, null, "LEGACY_AES256_GCM");
    }
}
