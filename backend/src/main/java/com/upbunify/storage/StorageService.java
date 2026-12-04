package com.upbunify.storage;

import org.slf4j.LoggerFactory;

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
     * O eroare doar se loghează: un fișier rămas în plus e mai puțin rău decât o ștergere picată.
     */
    default void deleteByUrl(String url) {
        if (!isPublicUrl(url)) {
            return;
        }
        try {
            delete(url.substring(publicUrl("").length()));
        } catch (RuntimeException exception) {
            LoggerFactory.getLogger(StorageService.class).warn("Could not delete {}: {}", url, exception.getMessage());
        }
    }
}
