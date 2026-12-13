package com.yashsomani.secure_file_transfer.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Default local-disk implementation storing encrypted objects in {@code encrypted-uploads/}.
 */
public class LocalFileSystemObjectStorage implements EncryptedObjectStorage {

    private final Path encryptedDirectory;

    public LocalFileSystemObjectStorage() {
        this(Paths.get("encrypted-uploads").toAbsolutePath().normalize());
    }

    public LocalFileSystemObjectStorage(Path encryptedDirectory) {
        this.encryptedDirectory = encryptedDirectory.toAbsolutePath().normalize();
    }

    @Override
    public void putObject(String objectName, Path sourceEncryptedFile) throws IOException {
        Files.createDirectories(encryptedDirectory);
        Path target = resolveSafePath(objectName);
        if (!target.equals(sourceEncryptedFile.toAbsolutePath().normalize())) {
            Files.move(sourceEncryptedFile, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    @Override
    public boolean objectExists(String objectName) throws IOException {
        Path target = resolveSafePath(objectName);
        return Files.isRegularFile(target);
    }

    @Override
    public InputStream openObjectStream(String objectName) throws IOException {
        Path target = resolveSafePath(objectName);
        if (!Files.isRegularFile(target)) {
            throw new IOException("Encrypted file not found!");
        }
        return Files.newInputStream(target);
    }

    @Override
    public void deleteObject(String objectName) throws IOException {
        Path target = resolveSafePath(objectName);
        Files.deleteIfExists(target);
    }

    @Override
    public boolean isRemote() {
        return false;
    }

    public Path getEncryptedDirectory() {
        return encryptedDirectory;
    }

    private Path resolveSafePath(String objectName) throws IOException {
        if (objectName == null || objectName.isBlank()) {
            throw new IOException("Invalid encrypted file!");
        }
        String safeName = Paths.get(objectName).getFileName().toString();
        if (!safeName.endsWith(".enc")) {
            throw new IOException("Invalid encrypted file!");
        }
        Path resolved = encryptedDirectory.resolve(safeName).normalize();
        if (!resolved.startsWith(encryptedDirectory)) {
            throw new IOException("Invalid storage path");
        }
        return resolved;
    }
}
