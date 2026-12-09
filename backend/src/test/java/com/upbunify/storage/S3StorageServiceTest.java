package com.upbunify.storage;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class S3StorageServiceTest {

    private static final String SUPABASE_PUBLIC = "https://ref.supabase.co/storage/v1/object/public/";

    @Test
    void storeUploadsToBucketAndReturnsSupabasePublicUrl() {
        S3Client s3Client = mock(S3Client.class);
        S3StorageService storage = new S3StorageService(s3Client, null, "media", "eu-central-1", SUPABASE_PUBLIC);
        byte[] content = {1, 2, 3};

        String url = storage.store("images/a.jpg", new ByteArrayInputStream(content), content.length, "image/jpeg");

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().bucket()).isEqualTo("media");
        assertThat(request.getValue().key()).isEqualTo("images/a.jpg");
        assertThat(request.getValue().contentType()).isEqualTo("image/jpeg");
        assertThat(url).isEqualTo("https://ref.supabase.co/storage/v1/object/public/media/images/a.jpg");
    }

    @Test
    void publicUrlFallsBackToAwsFormatWithoutBaseUrl() {
        S3StorageService storage = new S3StorageService(mock(S3Client.class), null, "media", "eu-central-1", "");

        assertThat(storage.publicUrl("images/a.jpg"))
                .isEqualTo("https://media.s3.eu-central-1.amazonaws.com/images/a.jpg");
    }

    @Test
    void storeWrapsSdkErrors() {
        S3Client s3Client = mock(S3Client.class);
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(SdkClientException.create("network down"));
        S3StorageService storage = new S3StorageService(s3Client, null, "media", "eu-central-1", SUPABASE_PUBLIC);
        byte[] content = {1};

        assertThatThrownBy(() -> storage.store("images/a.jpg", new ByteArrayInputStream(content), 1, "image/jpeg"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cloud storage");
    }

    /**
     * A download link for the private materials bucket, signed like StorageConfig does for Supabase (path style).
     * Expected result: the link points at the bucket and key, lives 5 minutes and asks for a download under the
     * original name; signing needs no network.
     */
    @Test
    void downloadUrlIsSignedForFiveMinutesWithTheOriginalName() {
        S3Presigner presigner = S3Presigner.builder()
                .region(Region.of("eu-central-1"))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("key", "secret")))
                .endpointOverride(URI.create("https://ref.supabase.co/storage/v1/s3"))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
        S3StorageService storage = new S3StorageService(mock(S3Client.class), presigner, "materials", "eu-central-1", SUPABASE_PUBLIC);

        String url = storage.downloadUrl("materials/a.pdf", "Curs 1.pdf", Duration.ofMinutes(5));

        assertThat(url).startsWith("https://ref.supabase.co/storage/v1/s3/materials/materials/a.pdf?")
                .contains("X-Amz-Expires=300")
                .contains("response-content-disposition=attachment")
                .contains("X-Amz-Signature=");
        presigner.close();
    }
}
