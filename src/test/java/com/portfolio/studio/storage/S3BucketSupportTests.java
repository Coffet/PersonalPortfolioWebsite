package com.portfolio.studio.storage;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class S3BucketSupportTests {

    @Test
    void skipsCreateWhenBucketAlreadyExists() {
        S3Client client = mock(S3Client.class);
        when(client.headBucket(any(HeadBucketRequest.class))).thenReturn(HeadBucketResponse.builder().build());

        assertThat(S3BucketSupport.ensureBucket(client, "portfolio-uploads", true)).isTrue();
        verify(client, never()).createBucket(any(CreateBucketRequest.class));
    }

    @Test
    void createsMissingBucketWhenAutoCreateEnabled() {
        S3Client client = mock(S3Client.class);
        when(client.headBucket(any(HeadBucketRequest.class)))
            .thenThrow(NoSuchBucketException.builder().message("missing").build());

        assertThat(S3BucketSupport.ensureBucket(client, "portfolio-uploads", true)).isTrue();
        verify(client).createBucket(any(CreateBucketRequest.class));
    }

    @Test
    void skipsCreateWhenAutoCreateDisabled() {
        S3Client client = mock(S3Client.class);
        when(client.headBucket(any(HeadBucketRequest.class)))
            .thenThrow(NoSuchBucketException.builder().message("missing").build());

        assertThat(S3BucketSupport.ensureBucket(client, "portfolio-uploads", false)).isFalse();
        verify(client, never()).createBucket(any(CreateBucketRequest.class));
    }

    @Test
    void continuesWithoutThrowingWhenEndpointIsUnreachable() {
        S3Client client = mock(S3Client.class);
        when(client.headBucket(any(HeadBucketRequest.class)))
            .thenThrow(SdkClientException.create("connection refused"));

        assertThat(S3BucketSupport.ensureBucket(client, "portfolio-uploads", true)).isFalse();
    }
}
