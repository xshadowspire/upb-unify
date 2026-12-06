package com.upbunify.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storeWritesFileAndReturnsPublicUrl() throws Exception {
        LocalFileStorageService storage = new LocalFileStorageService(tempDir, "http://localhost:8080/files/");
        byte[] content = "image-bytes".getBytes(StandardCharsets.UTF_8);

        String url = storage.store("images/a.jpg", new ByteArrayInputStream(content), content.length, "image/jpeg");

        assertThat(url).isEqualTo("http://localhost:8080/files/images/a.jpg");
        assertThat(Files.readAllBytes(tempDir.resolve("images/a.jpg"))).isEqualTo(content);
    }

    @Test
    void storeRejectsKeysOutsideTheStorageDirectory() {
        LocalFileStorageService storage = new LocalFileStorageService(tempDir.resolve("uploads"), "http://localhost/files");
        byte[] content = {1, 2, 3};

        assertThatThrownBy(() -> storage.store("../escape.jpg", new ByteArrayInputStream(content), content.length, "image/jpeg"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(tempDir.resolve("escape.jpg")).doesNotExist();
    }

    @Test
    void isPublicUrlAcceptsOnlyFilesFromThisStorage() {
        LocalFileStorageService storage = new LocalFileStorageService(tempDir, "http://localhost/files");

        assertThat(storage.isPublicUrl(storage.publicUrl("images/a.jpg"))).isTrue();
        assertThat(storage.isPublicUrl("https://tracker.example/pixel.png")).isFalse();
        assertThat(storage.isPublicUrl("http://localhost/filesX/a.jpg")).isFalse();
        assertThat(storage.isPublicUrl("http://localhost.tracker.example/files/a.jpg")).isFalse();
    }

    @Test
    void deleteByUrlRemovesOnlyFilesInsideThisStorage() throws Exception {
        LocalFileStorageService storage = new LocalFileStorageService(tempDir.resolve("uploads"), "http://localhost/files");
        byte[] content = {1, 2, 3};
        String url = storage.store("images/a.jpg", new ByteArrayInputStream(content), content.length, "image/jpeg");
        Files.write(tempDir.resolve("outside.jpg"), content);

        storage.deleteByUrl(url);
        storage.deleteByUrl(url); // already gone: no error
        storage.deleteByUrl("http://localhost/files/../outside.jpg");
        storage.deleteByUrl("https://tracker.example/images/a.jpg");
        storage.deleteByUrl(null);

        assertThat(tempDir.resolve("uploads/images/a.jpg")).doesNotExist();
        assertThat(tempDir.resolve("outside.jpg")).exists();
    }

    @Test
    void deleteByUrlInsideATransactionWaitsForTheCommit() throws Exception {
        LocalFileStorageService storage = new LocalFileStorageService(tempDir, "http://localhost/files");
        byte[] content = {1, 2, 3};
        String url = storage.store("images/a.jpg", new ByteArrayInputStream(content), content.length, "image/jpeg");

        TransactionSynchronizationManager.initSynchronization();
        try {
            storage.deleteByUrl(url);
            // Până la commit poza rămâne: dacă tranzacția dă rollback, postarea încă o folosește.
            assertThat(tempDir.resolve("images/a.jpg")).exists();
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertThat(tempDir.resolve("images/a.jpg")).doesNotExist();
    }
}
