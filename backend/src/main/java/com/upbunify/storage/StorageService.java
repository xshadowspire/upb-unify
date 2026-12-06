package com.upbunify.storage;

import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.InputStream;

/**
 * Locul unde se salvează fișierele urcate (imagini, mai târziu și materiale).
 * Implementarea se alege din app.storage.provider:
 * <ul>
 *   <li>{@code local}: {@link LocalFileStorageService}, pe disc, pentru dezvoltare;</li>
 *   <li>{@code s3}: {@link S3StorageService}, pentru Supabase Storage sau orice API S3.</li>
 * </ul>
 */
public interface StorageService {

    /**
     * Salvează conținutul sub cheia dată și întoarce URL-ul public al fișierului.
     *
     * @param key           calea obiectului, de ex. {@code images/<uuid>.jpg}
     * @param data          conținutul; nu e închis de această metodă
     * @param contentLength mărimea în bytes
     * @param contentType   tipul MIME
     */
    String store(String key, InputStream data, long contentLength, String contentType);

    /** URL-ul public pentru o cheie deja salvată. */
    String publicUrl(String key);

    /** True dacă URL-ul arată spre un fișier din acest storage, nu spre un server străin. */
    default boolean isPublicUrl(String url) {
        return url != null && url.startsWith(publicUrl(""));
    }

    /** Șterge fișierul cu cheia dată; o cheie care nu există nu e o eroare. */
    void delete(String key);

    /**
     * Șterge fișierul din spatele unui URL întors de {@link #store}; URL-urile străine sunt ignorate.
     * Într-o tranzacție ștergerea așteaptă commit-ul: la rollback rândul rămâne și trebuie să-și găsească poza.
     * O eroare doar se loghează: un fișier rămas în plus e mai puțin rău decât o ștergere picată.
     */
    default void deleteByUrl(String url) {
        if (!isPublicUrl(url)) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteNow(url);
                }
            });
        } else {
            deleteNow(url);
        }
    }

    private void deleteNow(String url) {
        try {
            delete(url.substring(publicUrl("").length()));
        } catch (RuntimeException exception) {
            LoggerFactory.getLogger(StorageService.class).warn("Could not delete {}: {}", url, exception.getMessage());
        }
    }
}
