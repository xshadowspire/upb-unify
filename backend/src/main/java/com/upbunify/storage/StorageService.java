package com.upbunify.storage;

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
}
