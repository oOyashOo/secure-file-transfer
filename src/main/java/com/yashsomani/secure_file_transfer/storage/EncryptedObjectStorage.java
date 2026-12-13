package com.yashsomani.secure_file_transfer.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/**
 * Storage abstraction for encrypted ciphertext payloads ({@code *.enc}).
 * Supports both local filesystem storage and S3-compatible object storage
 * (Cloudflare R2, AWS S3, Backblaze B2, MinIO).
 */
public interface EncryptedObjectStorage {

    /**
     * Stores an encrypted artifact from {@code sourceEncryptedFile} under {@code objectName}.
     */
    void putObject(String objectName, Path sourceEncryptedFile) throws IOException;

    /**
     * Checks whether an encrypted artifact exists in configured storage.
     */
    boolean objectExists(String objectName) throws IOException;

    /**
     * Opens a stream reading the encrypted bytes of {@code objectName}.
     */
    InputStream openObjectStream(String objectName) throws IOException;

    /**
     * Deletes {@code objectName} if present.
     */
    void deleteObject(String objectName) throws IOException;

    /**
     * Returns {@code true} when backed by remote object storage (meaning local
     * staging copies created during encryption can be deleted immediately after upload).
     */
    boolean isRemote();
}
