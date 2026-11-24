package com.upbunify.storage;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.ByteArrayInputStream;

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
        S3StorageService storage = new S3StorageService(s3Client, "media", "eu-central-1", SUPABASE_PUBLIC);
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
        S3StorageService storage = new S3StorageService(mock(S3Client.class), "media", "eu-central-1", "");

        assertThat(storage.publicUrl("images/a.jpg"))
                .isEqualTo("https://media.s3.eu-central-1.amazonaws.com/images/a.jpg");
    }

    @Test
    void storeWrapsSdkErrors() {
        S3Client s3Client = mock(S3Client.class);
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(SdkClientException.create("network down"));
        S3StorageService storage = new S3StorageService(s3Client, "media", "eu-central-1", SUPABASE_PUBLIC);
        byte[] content = {1};

        assertThatThrownBy(() -> storage.store("images/a.jpg", new ByteArrayInputStream(content), 1, "image/jpeg"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cloud storage");
    }
}
