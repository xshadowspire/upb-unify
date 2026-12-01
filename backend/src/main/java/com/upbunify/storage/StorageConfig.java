package com.upbunify.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.net.URI;
import java.nio.file.Path;

/** Alege implementarea {@link StorageService} după app.storage.provider. */
@Configuration
public class StorageConfig {

    @Bean
    @ConditionalOnProperty(name = "app.storage.provider", havingValue = "local")
    public LocalFileStorageService localFileStorageService(
            @Value("${app.storage.local.directory}") String directory,
            @Value("${app.storage.public-base-url}") String publicBaseUrl) {
        return new LocalFileStorageService(Path.of(directory), publicBaseUrl);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3", matchIfMissing = true)
    public S3Client s3Client(
            @Value("${app.storage.s3.endpoint}") String endpoint,
            @Value("${app.storage.s3.region}") String region,
            @Value("${app.storage.s3.access-key}") String accessKey,
            @Value("${app.storage.s3.secret-key}") String secretKey) {
        if (accessKey.isBlank() || secretKey.isBlank()) {
            throw new IllegalStateException(
                    "STORAGE_ACCESS_KEY and STORAGE_SECRET_KEY must be set when app.storage.provider=s3. "
                            + "For local development use the 'local' profile.");
        }

        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                // Furnizorii S3 non-AWS (ex. Supabase) nu acceptă mereu checksum-urile implicite noi.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);

        if (!endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint)).forcePathStyle(true);
        }
        return builder.build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3", matchIfMissing = true)
    public S3StorageService s3StorageService(
            S3Client s3Client,
            @Value("${app.storage.s3.bucket}") String bucket,
            @Value("${app.storage.s3.region}") String region,
            @Value("${app.storage.public-base-url}") String publicBaseUrl) {
        return new S3StorageService(s3Client, bucket, region, publicBaseUrl);
    }
}
