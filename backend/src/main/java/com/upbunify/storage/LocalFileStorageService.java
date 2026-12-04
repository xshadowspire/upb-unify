package com.upbunify.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Salvează fișierele pe disc. Folosit în dezvoltare (profilul local) și în teste,
 * ca aplicația să meargă fără niciun cont extern. Fișierele sunt servite la /files/**
 * de {@link LocalFilesWebConfig}.
 */
public class LocalFileStorageService implements StorageService {

    private final Path root;
    private final String publicBaseUrl;

    public LocalFileStorageService(Path root, String publicBaseUrl) {
        this.root = root.toAbsolutePath().normalize();
        this.publicBaseUrl = StorageUrls.trimTrailingSlash(publicBaseUrl);
        try {
            Files.createDirectories(this.root);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot create local storage directory " + this.root, exception);
        }
    }

    @Override
    public String store(String key, InputStream data, long contentLength, String contentType) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(data, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to store file " + key, exception);
        }
        return publicUrl(key);
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to delete file " + key, exception);
        }
    }

    @Override
    public String publicUrl(String key) {
        return publicBaseUrl + "/" + key;
    }

    public Path root() {
        return root;
    }

    private Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return target;
    }
}
