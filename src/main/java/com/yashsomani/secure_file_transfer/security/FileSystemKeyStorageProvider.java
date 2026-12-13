package com.yashsomani.secure_file_transfer.security;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FileSystemKeyStorageProvider implements KeyStorageProvider {

    private final Path keyDirectory;
    private final Path registryFile;
    private final Path activeKekFile;
    private final String masterKey;

    public FileSystemKeyStorageProvider() {
        this(Paths.get("keys").toAbsolutePath().normalize(), "");
    }

    @Autowired
    public FileSystemKeyStorageProvider(@Value("${app.encryption.master-key:}") String masterKey) {
        this(Paths.get("keys").toAbsolutePath().normalize(), masterKey);
    }

    public FileSystemKeyStorageProvider(Path keyDirectory) {
        this(keyDirectory, "");
    }

    public FileSystemKeyStorageProvider(Path keyDirectory, String masterKey) {
        this.keyDirectory = keyDirectory;
        this.registryFile = keyDirectory.resolve("key-registry.txt");
        this.activeKekFile = keyDirectory.resolve("active-kek.txt");
        this.masterKey = masterKey == null ? "" : masterKey.trim();
    }

    private Path getKeyPath(String keyVersion) {

        if ("v1".equals(keyVersion)) {
            return keyDirectory.resolve("aes-256.key");
        }
        if ("v2".equals(keyVersion)) {
            return keyDirectory.resolve("aes-256-v2.key");
        }
        if ("totp-kek".equals(keyVersion)) {
            return keyDirectory.resolve("totp-kek.key");
        }
        if (keyVersion != null && keyVersion.matches("^kek-v\\d+$")) {
            return keyDirectory.resolve("aes-256-" + keyVersion + ".key");
        }
        throw new IllegalArgumentException(
                "Unsupported key version: " + keyVersion);
    }

    private java.util.Set<String> loadRegisteredVersions()
            throws Exception {

        if (!Files.exists(registryFile)) {
            return new java.util.HashSet<>();
        }

        return new java.util.HashSet<>(
                Files.readAllLines(registryFile));
    }

    private void registerKeyVersion(String keyVersion)
            throws Exception {

        java.util.Set<String> versions = loadRegisteredVersions();

        if (!versions.contains(keyVersion)) {
            Files.writeString(
                    registryFile,
                    keyVersion + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        }
    }

    @Override
    public synchronized void storeKey(String keyVersion, SecretKey secretKey)
            throws Exception {

        Files.createDirectories(keyDirectory);

        Path keyPath = getKeyPath(keyVersion);

        java.util.Set<String> versions = loadRegisteredVersions();

        if (versions.contains(keyVersion)) {
            throw new IllegalStateException(
                    "Previously registered key is missing: " + keyVersion);
        }

        if (Files.exists(keyPath)) {
            throw new IllegalStateException(
                    "Key file already exists but is not registered: " + keyVersion);
        }

        // Register the version before creating the key.
        registerKeyVersion(keyVersion);

        Files.write(
                keyPath,
                secretKey.getEncoded(),
                StandardOpenOption.CREATE_NEW);
    }

    @Override
    public SecretKey loadKey(String keyVersion) throws Exception {

        java.util.Set<String> versions = loadRegisteredVersions();

        Path keyPath = getKeyPath(keyVersion);

        if (versions.contains(keyVersion) && !Files.isRegularFile(keyPath)) {
            throw new IllegalStateException(
                    "Registered AES key is missing: " + keyVersion);
        }

        if (Files.isRegularFile(keyPath)) {
            byte[] keyBytes = Files.readAllBytes(keyPath);

            if (keyBytes.length != 32) {
                throw new IllegalStateException(
                        "Invalid AES-256 key: " + keyVersion);
            }

            registerKeyVersion(keyVersion);

            return new SecretKeySpec(keyBytes, "AES");
        }

        SecretKey derived = deriveDeterministicKekIfConfigured(keyVersion);
        if (derived != null) {
            return derived;
        }

        throw new IllegalStateException(
                "Key not found: " + keyVersion);
    }

    @Override
    public boolean keyExists(String keyVersion) throws Exception {
        if (Files.isRegularFile(getKeyPath(keyVersion))) {
            return true;
        }
        return deriveDeterministicKekIfConfigured(keyVersion) != null;
    }

    private SecretKey deriveDeterministicKekIfConfigured(String keyVersion) throws Exception {
        if (masterKey.isEmpty() || masterKey.startsWith("CHANGE_ME")) {
            return null;
        }
        if (keyVersion == null || !keyVersion.matches("^kek-v\\d+$")) {
            return null;
        }
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(masterKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] derived = mac.doFinal(("SecureVault:file-kek:" + keyVersion).getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(derived, "AES");
    }

    @Override
    public synchronized String getActiveKekVersion() throws Exception {
        if (Files.isRegularFile(activeKekFile)) {
            String value = Files.readString(activeKekFile).trim();
            if (value.matches("^kek-v\\d+$")) {
                return value;
            }
        }
        return "kek-v3";
    }

    @Override
    public synchronized void setActiveKekVersion(String keyVersion) throws Exception {
        if (keyVersion == null || !keyVersion.matches("^kek-v\\d+$")) {
            throw new IllegalArgumentException("Invalid KEK version: " + keyVersion);
        }
        Files.createDirectories(keyDirectory);
        Files.writeString(activeKekFile, keyVersion);
    }
}
