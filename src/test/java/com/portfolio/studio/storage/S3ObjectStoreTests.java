package com.portfolio.studio.storage;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class S3ObjectStoreTests {

    private static final byte[] PIXEL_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    );

    @TempDir
    Path tempDir;

    @Test
    void prefixesKeysWhenConfiguredAndUploadsViaSdk() throws Exception {
        S3Client client = mock(S3Client.class);
        S3ObjectStore store = new S3ObjectStore(client, "portfolio-uploads", "/site/media/");

        store.put("gallery/one.png", new ByteArrayInputStream(PIXEL_PNG), PIXEL_PNG.length, "image/png");

        verify(client).putObject(
            argThat((PutObjectRequest req) ->
                "portfolio-uploads".equals(req.bucket())
                    && "site/media/gallery/one.png".equals(req.key())
                    && "image/png".equals(req.contentType())
            ),
            any(RequestBody.class)
        );
    }

    @Test
    void returnsEmptyOnMissingObjectAndExistsCheck() throws Exception {
        S3Client client = mock(S3Client.class);
        when(client.getObject(any(GetObjectRequest.class)))
            .thenThrow(NoSuchKeyException.builder().message("missing").build());
        when(client.headObject(any(HeadObjectRequest.class)))
            .thenThrow(NoSuchKeyException.builder().message("missing").build());
        S3ObjectStore store = new S3ObjectStore(client, "portfolio-uploads");

        assertThat(store.get("gallery/missing.png")).isEmpty();
        assertThat(store.exists("gallery/missing.png")).isFalse();

        when(client.headObject(any(HeadObjectRequest.class)))
            .thenReturn(HeadObjectResponse.builder().contentLength((long) PIXEL_PNG.length).build());
        assertThat(store.exists("gallery/present.png")).isTrue();
    }

    @Test
    void verifiesSha256ContentMatchAgainstLocalFile() throws Exception {
        S3Client client = mock(S3Client.class);
        GetObjectResponse responseMeta = GetObjectResponse.builder()
            .contentLength((long) PIXEL_PNG.length)
            .contentType("image/png")
            .build();
        when(client.getObject(any(GetObjectRequest.class)))
            .thenAnswer(invocation -> new ResponseInputStream<>(
                responseMeta,
                AbortableInputStream.create(new ByteArrayInputStream(PIXEL_PNG))
            ));

        Path same = tempDir.resolve("same.png");
        Path different = tempDir.resolve("different.png");
        Files.write(same, PIXEL_PNG);
        Files.writeString(different, "not-the-same-bytes");

        S3ObjectStore store = new S3ObjectStore(client, "portfolio-uploads");

        assertThat(store.hasMatchingContent("gallery/same.png", same)).isTrue();
        assertThat(store.hasMatchingContent("gallery/same.png", different)).isFalse();

        store.deleteIfPresent("gallery/same.png");
        verify(client).deleteObject(any(DeleteObjectRequest.class));
    }
}
