package com.yashsomani.secure_file_transfer;

import com.yashsomani.secure_file_transfer.security.KeyStorageProvider;
import com.yashsomani.secure_file_transfer.storage.EncryptedObjectStorage;
import com.yashsomani.secure_file_transfer.storage.LocalFileSystemObjectStorage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Cryptographic file service implementing AES-256-GCM envelope encryption.
 *
 * <p>New uploads generate a unique 256-bit Data Encryption Key (DEK) per file,
 * encrypt the file content using AES-256-GCM with a unique 12-byte random nonce,
 * and wrap the DEK with the active Key Encryption Key (KEK) managed by
 * {@link KeyStorageProvider}. Legacy {@code v1} and {@code v2} files encrypted
 * directly under shared keys remain fully readable for backward compatibility.</p>
 */
@Service
public class FileEncryptionService {

    public static final String ENVELOPE_SCHEME = "ENVELOPE_AES256_GCM";
    public static final String LEGACY_SCHEME = "LEGACY_AES256_GCM";

    private static final int KEY_SIZE = 256;
    private static final int NONCE_SIZE = 12;
    private static final int TAG_SIZE = 128;

    private final KeyStorageProvider keyStorageProvider;
    private final EncryptedObjectStorage objectStorage;
    private final SecureRandom secureRandom = new SecureRandom();

    private final Path encryptedDirectory = Paths.get("encrypted-uploads").toAbsolutePath().normalize();
    private final Path decryptedDirectory = Paths.get("decrypted-uploads").toAbsolutePath().normalize();

    public FileEncryptionService(KeyStorageProvider keyStorageProvider) {
        this(keyStorageProvider, new LocalFileSystemObjectStorage());
    }

    @Autowired
    public FileEncryptionService(
            KeyStorageProvider keyStorageProvider,
            EncryptedObjectStorage objectStorage) {
        this.keyStorageProvider = keyStorageProvider;
        this.objectStorage = objectStorage;
    }

    public EncryptionResult encryptFile(MultipartFile file) throws Exception {
        try (InputStream in = file.getInputStream()) {
            return encryptStream(in, file.getOriginalFilename());
        }
    }

    public EncryptionResult encryptFile(Path sourcePath, String originalFilename) throws Exception {
        try (InputStream in = Files.newInputStream(sourcePath)) {
            return encryptStream(in, originalFilename);
        }
    }

    private EncryptionResult encryptStream(InputStream inputStream, String originalFilename) throws Exception {
        Files.createDirectories(encryptedDirectory);

        String kekVersion = keyStorageProvider.getActiveKekVersion();
        SecretKey kek = loadOrCreateKey(kekVersion);
        SecretKey dek = generateRandomAesKey();

        byte[] fileNonce = new byte[NONCE_SIZE];
        secureRandom.nextBytes(fileNonce);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, dek, new GCMParameterSpec(TAG_SIZE, fileNonce));

        String originalName = (originalFilename == null || originalFilename.isBlank())
                ? "uploaded-file"
                : Paths.get(originalFilename).getFileName().toString();

        String encryptedFileName = UUID.randomUUID() + "_" + originalName + ".enc";
        Path destination = encryptedDirectory.resolve(encryptedFileName).normalize();
        if (!destination.startsWith(encryptedDirectory)) {
            throw new IOException("Invalid storage path");
        }

        try (OutputStream outputStream = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW)) {
            outputStream.write(fileNonce);

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                byte[] encrypted = cipher.update(buffer, 0, bytesRead);
                if (encrypted != null) {
                    outputStream.write(encrypted);
                }
            }

            byte[] finalBytes = cipher.doFinal();
            outputStream.write(finalBytes);
        } catch (Exception e) {
            Files.deleteIfExists(destination);
            throw e;
        }

        if (objectStorage.isRemote()) {
            try {
                objectStorage.putObject(encryptedFileName, destination);
            } finally {
                Files.deleteIfExists(destination);
            }
        }

        String wrappedDek = wrapDek(dek, kek);
        return new EncryptionResult(encryptedFileName, kekVersion, wrappedDek, ENVELOPE_SCHEME);
    }

    public String calculateSha256(MultipartFile file) throws Exception {
        try (InputStream inputStream = file.getInputStream()) {
            return calculateSha256(inputStream);
        }
    }

    public String calculateSha256(Path path) throws Exception {
        try (InputStream inputStream = Files.newInputStream(path)) {
            return calculateSha256(inputStream);
        }
    }

    private String calculateSha256(InputStream inputStream) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = inputStream.read(buffer)) != -1) {
            digest.update(buffer, 0, bytesRead);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    public void decryptFileToStream(String encryptedFileName, String keyVersion, OutputStream outputStream)
            throws Exception {
        decryptFileToStream(encryptedFileName, keyVersion, null, outputStream);
    }

    public void decryptFileToStream(
            String encryptedFileName,
            String keyVersion,
            String wrappedDataKey,
            OutputStream outputStream) throws Exception {

        String safeEncrypted = validateSafeEncryptedName(encryptedFileName);
        SecretKey decryptionKey = resolveDecryptionKey(keyVersion, wrappedDataKey);

        try (InputStream inputStream = objectStorage.openObjectStream(safeEncrypted)) {
            byte[] nonce = inputStream.readNBytes(NONCE_SIZE);
            if (nonce.length != NONCE_SIZE) {
                throw new IOException("Invalid encrypted file!");
            }

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, decryptionKey, new GCMParameterSpec(TAG_SIZE, nonce));

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                byte[] decrypted = cipher.update(buffer, 0, bytesRead);
                if (decrypted != null) {
                    outputStream.write(decrypted);
                }
            }

            byte[] finalBytes = cipher.doFinal();
            outputStream.write(finalBytes);
        }
    }

    public String decryptFile(String encryptedFileName, String keyVersion) throws Exception {
        Files.createDirectories(decryptedDirectory);

        String safeEncrypted = validateSafeEncryptedName(encryptedFileName);

        String storedName = safeEncrypted.substring(0, safeEncrypted.length() - 4);
        int separator = storedName.indexOf('_');
        if (separator == -1 || separator == storedName.length() - 1) {
            throw new IOException("Invalid encrypted file name!");
        }
        String fileId = storedName.substring(0, separator);
        String originalName = storedName.substring(separator + 1);
        String decryptedFileName = fileId + "_" + originalName;
        Path destination = decryptedDirectory.resolve(decryptedFileName);

        SecretKey secretKey = loadExistingKey(keyVersion);
        Path temporaryFile = decryptToTemporaryFileInternal(safeEncrypted, secretKey);

        boolean successful = false;
        try {
            Files.move(temporaryFile, destination, StandardCopyOption.REPLACE_EXISTING);
            successful = true;
        } finally {
            if (!successful) {
                Files.deleteIfExists(temporaryFile);
            }
        }
        return decryptedFileName;
    }

    public Path decryptToTemporaryFile(String encryptedFileName, String keyVersion) throws Exception {
        return decryptToTemporaryFile(encryptedFileName, keyVersion, null);
    }

    public Path decryptToTemporaryFile(
            String encryptedFileName,
            String keyVersion,
            String wrappedDataKey) throws Exception {

        Files.createDirectories(decryptedDirectory);
        String safeEncrypted = validateSafeEncryptedName(encryptedFileName);
        SecretKey decryptionKey = resolveDecryptionKey(keyVersion, wrappedDataKey);
        return decryptToTemporaryFileInternal(safeEncrypted, decryptionKey);
    }

    /**
     * Re-wraps a per-file DEK from {@code currentKekVersion} to {@code targetKekVersion}
     * without re-encrypting the underlying file bytes on disk.
     */
    public String rewrapDataKey(
            String currentKekVersion,
            String wrappedDataKey,
            String targetKekVersion) throws Exception {

        if (wrappedDataKey == null || wrappedDataKey.isBlank()) {
            throw new IllegalArgumentException("File does not use envelope encryption.");
        }
        SecretKey currentKek = loadExistingKey(currentKekVersion);
        SecretKey targetKek = loadOrCreateKey(targetKekVersion);
        SecretKey dek = unwrapDek(wrappedDataKey, currentKek);
        return wrapDek(dek, targetKek);
    }

    public String createNextKekVersion() throws Exception {
        String current = keyStorageProvider.getActiveKekVersion();
        int currentNum = 3;
        if (current != null && current.startsWith("kek-v")) {
            try {
                currentNum = Integer.parseInt(current.substring(5));
            } catch (NumberFormatException ignored) {
            }
        }
        String nextVersion = "kek-v" + (currentNum + 1);
        loadOrCreateKey(nextVersion);
        keyStorageProvider.setActiveKekVersion(nextVersion);
        return nextVersion;
    }

    public String getActiveKekVersion() throws Exception {
        return keyStorageProvider.getActiveKekVersion();
    }

    /**
     * Verifies both the encrypted object file and its decryption key exist on disk
     * before committing download quota or opening a download stream.
     */
    public void verifyArtifactAvailable(String encryptedFileName, String keyVersion) {
        if (encryptedFileName == null || encryptedFileName.isBlank()) {
            throw new java.util.NoSuchElementException("Encrypted file payload is missing.");
        }
        try {
            String safeName = validateSafeEncryptedName(encryptedFileName);
            if (!objectStorage.objectExists(safeName)) {
                throw new java.util.NoSuchElementException("Encrypted file payload is unavailable on server storage.");
            }
            if (!keyStorageProvider.keyExists(keyVersion)) {
                throw new java.util.NoSuchElementException("Decryption key is unavailable on server storage.");
            }
        } catch (java.util.NoSuchElementException e) {
            throw e;
        } catch (Exception e) {
            throw new java.util.NoSuchElementException("Encrypted file payload is unavailable on server storage.");
        }
    }

    private String validateSafeEncryptedName(String encryptedFileName) throws IOException {
        if (encryptedFileName == null || encryptedFileName.isBlank()) {
            throw new IOException("Invalid encrypted file!");
        }
        String safeName = Paths.get(encryptedFileName).getFileName().toString();
        if (!safeName.endsWith(".enc")) {
            throw new IOException("Invalid encrypted file!");
        }
        return safeName;
    }

    private SecretKey resolveDecryptionKey(String keyVersion, String wrappedDataKey) throws Exception {
        SecretKey kekOrLegacyKey = loadExistingKey(keyVersion);
        if (wrappedDataKey != null && !wrappedDataKey.isBlank()) {
            return unwrapDek(wrappedDataKey, kekOrLegacyKey);
        }
        return kekOrLegacyKey;
    }

    private String wrapDek(SecretKey dek, SecretKey kek) throws Exception {
        byte[] wrapNonce = new byte[NONCE_SIZE];
        secureRandom.nextBytes(wrapNonce);

        Cipher wrapCipher = Cipher.getInstance("AES/GCM/NoPadding");
        wrapCipher.init(Cipher.ENCRYPT_MODE, kek, new GCMParameterSpec(TAG_SIZE, wrapNonce));
        byte[] wrappedBytes = wrapCipher.doFinal(dek.getEncoded());

        byte[] combined = new byte[wrapNonce.length + wrappedBytes.length];
        System.arraycopy(wrapNonce, 0, combined, 0, wrapNonce.length);
        System.arraycopy(wrappedBytes, 0, combined, wrapNonce.length, wrappedBytes.length);
        return Base64.getEncoder().encodeToString(combined);
    }

    private SecretKey unwrapDek(String wrappedDataKey, SecretKey kek) throws Exception {
        byte[] combined = Base64.getDecoder().decode(wrappedDataKey);
        if (combined.length <= NONCE_SIZE) {
            throw new IOException("Corrupted wrapped data key");
        }
        byte[] wrapNonce = new byte[NONCE_SIZE];
        byte[] wrappedBytes = new byte[combined.length - NONCE_SIZE];
        System.arraycopy(combined, 0, wrapNonce, 0, NONCE_SIZE);
        System.arraycopy(combined, NONCE_SIZE, wrappedBytes, 0, wrappedBytes.length);

        Cipher unwrapCipher = Cipher.getInstance("AES/GCM/NoPadding");
        unwrapCipher.init(Cipher.DECRYPT_MODE, kek, new GCMParameterSpec(TAG_SIZE, wrapNonce));
        byte[] rawDek = unwrapCipher.doFinal(wrappedBytes);
        return new SecretKeySpec(rawDek, "AES");
    }

    private Path decryptToTemporaryFileInternal(String safeEncryptedName, SecretKey secretKey) throws Exception {
        Path temporaryFile = Files.createTempFile(decryptedDirectory, "decrypt-", ".tmp");

        try (
                InputStream inputStream = objectStorage.openObjectStream(safeEncryptedName);
                OutputStream outputStream = Files.newOutputStream(temporaryFile)) {
            byte[] nonce = inputStream.readNBytes(NONCE_SIZE);
            if (nonce.length != NONCE_SIZE) {
                throw new IOException("Invalid encrypted file!");
            }

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_SIZE, nonce));

            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                byte[] decrypted = cipher.update(buffer, 0, bytesRead);
                if (decrypted != null) {
                    outputStream.write(decrypted);
                }
            }

            byte[] finalBytes = cipher.doFinal();
            outputStream.write(finalBytes);
        } catch (Exception e) {
            Files.deleteIfExists(temporaryFile);
            throw e;
        }

        return temporaryFile;
    }

    private SecretKey generateRandomAesKey() throws Exception {
        KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
        keyGenerator.init(KEY_SIZE);
        return keyGenerator.generateKey();
    }

    private SecretKey loadOrCreateKey(String keyVersion) throws Exception {
        if (keyStorageProvider.keyExists(keyVersion)) {
            return keyStorageProvider.loadKey(keyVersion);
        }

        if ("v1".equals(keyVersion) && Files.exists(encryptedDirectory)) {
            try (var files = Files.list(encryptedDirectory)) {
                boolean encryptedFilesExist = files
                        .anyMatch(path -> path.getFileName().toString().endsWith(".enc"));
                if (encryptedFilesExist) {
                    throw new IllegalStateException(
                            "Original v1 AES key is missing. Refusing to generate a replacement.");
                }
            }
        }

        SecretKey secretKey = generateRandomAesKey();
        try {
            keyStorageProvider.storeKey(keyVersion, secretKey);
            return secretKey;
        } catch (java.nio.file.FileAlreadyExistsException e) {
            return keyStorageProvider.loadKey(keyVersion);
        }
    }

    private SecretKey loadExistingKey(String keyVersion) throws Exception {
        return keyStorageProvider.loadKey(keyVersion);
    }

    public void deleteStoredFiles(String encryptedFileName) throws IOException {
        String safeName = Paths.get(encryptedFileName).getFileName().toString();
        if (!safeName.endsWith(".enc")) {
            throw new IOException("Invalid encrypted filename!");
        }

        String storedName = safeName.substring(0, safeName.length() - 4);
        int separator = storedName.indexOf('_');
        if (separator == -1) {
            throw new IOException("Invalid encrypted filename!");
        }

        String fileId = storedName.substring(0, separator);
        Path encryptedPath = encryptedDirectory.resolve(safeName).normalize();
        if (!encryptedPath.startsWith(encryptedDirectory)) {
            throw new IOException("Invalid file path!");
        }

        if (Files.exists(decryptedDirectory)) {
            try (var files = Files.list(decryptedDirectory)) {
                var decryptedFiles = files
                        .filter(path -> path.getFileName().toString().startsWith(fileId + "_"))
                        .toList();
                for (Path path : decryptedFiles) {
                    Files.deleteIfExists(path);
                }
            }
        }

        objectStorage.deleteObject(safeName);
        Files.deleteIfExists(encryptedPath);
    }
}
