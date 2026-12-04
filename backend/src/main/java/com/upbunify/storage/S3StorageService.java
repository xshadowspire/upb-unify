package com.upbunify.storage;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.InputStream;

/**
 * Salvează fișierele printr-un API compatibil S3: Supabase Storage în producție
 * (endpoint propriu + path-style) sau AWS S3 (fără endpoint).
 */
public class S3StorageService implements StorageService {

    private final S3Client s3Client;
    private final String bucket;
    private final String region;
    private final String publicBaseUrl;

    /**
     * @param publicBaseUrl pentru Supabase: {@code https://<ref>.supabase.co/storage/v1/object/public};
     *                      gol pentru AWS S3 (se folosește URL-ul standard al bucket-ului)
     */
    public S3StorageService(S3Client s3Client, String bucket, String region, String publicBaseUrl) {
        this.s3Client = s3Client;
        this.bucket = bucket;
        this.region = region;
        this.publicBaseUrl = StorageUrls.trimTrailingSlash(publicBaseUrl);
    }

    @Override
    public String store(String key, InputStream data, long contentLength, String contentType) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .build();
        try {
            s3Client.putObject(request, RequestBody.fromInputStream(data, contentLength));
        } catch (SdkException exception) {
            throw new IllegalStateException("Failed to upload file to cloud storage.", exception);
        }
        return publicUrl(key);
    }

    @Override
    public void delete(String key) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (SdkException exception) {
            throw new IllegalStateException("Failed to delete file from cloud storage.", exception);
        }
    }

    @Override
    public String publicUrl(String key) {
        if (publicBaseUrl.isEmpty()) {
            return String.format("https://%s.s3.%s.amazonaws.com/%s", bucket, region, key);
        }
        return publicBaseUrl + "/" + bucket + "/" + key;
    }
}
