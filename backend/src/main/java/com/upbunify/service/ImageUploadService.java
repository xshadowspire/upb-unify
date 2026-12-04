package com.upbunify.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.storage.StorageService;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.UUID;

/**
 * Salvează imaginile deja procesate (redimensionate, filtrate, optimizate)
 * prin {@link StorageService}: pe disc local sau în Supabase Storage.
 */
@Service
public class ImageUploadService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageUploadService.class);
    private static final String KEY_PREFIX = "images/";
    private static final String DEFAULT_EXTENSION = ".jpg";

    private final StorageService storageService;

    public ImageUploadService(StorageService storageService) {
        this.storageService = storageService;
    }

    /**
     * Salvează imaginea și întoarce URL-ul ei public.
     *
     * @param inputStream   conținutul imaginii
     * @param contentLength mărimea în bytes
     * @param contentType   tipul MIME
     * @param extension     extensia cu punct (ex. ".jpg"); implicit ".jpg"
     */
    public String upload(InputStream inputStream, long contentLength, String contentType, String extension) {
        if (inputStream == null || contentLength <= 0) {
            throw new IllegalArgumentException("Image stream is empty.");
        }

        String safeExtension = extension == null || extension.isBlank() ? DEFAULT_EXTENSION : extension;
        String key = KEY_PREFIX + UUID.randomUUID() + safeExtension;

        String url = storageService.store(key, inputStream, contentLength, contentType);
        LOGGER.info("Image stored with key: {}", key);
        return url;
    }

    /** Șterge o imagine salvată de {@link #upload}; null și URL-urile străine sunt ignorate. */
    public void delete(String url) {
        storageService.deleteByUrl(url);
    }
}
