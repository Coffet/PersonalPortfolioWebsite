package com.portfolio.studio.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import com.portfolio.studio.service.MediaStorageService;
import com.portfolio.studio.service.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MediaStorageServiceTests {

    private static final byte[] PIXEL_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    );

    @TempDir
    Path tempDir;

    private LocalDiskObjectStore localDiskObjectStore;

    @BeforeEach
    void setUp() {
        localDiskObjectStore = new LocalDiskObjectStore(tempDir);
    }

    @Test
    void storeWritesToDiskWhenS3IsOff() {
        MediaStorageService service = new MediaStorageService(localDiskObjectStore, emptyProvider());

        StorageService.StoredFile stored = service.store(png("shot.png"), "gallery");

        assertThat(stored.publicPath()).startsWith("/uploads/gallery/");
        String key = stored.publicPath().substring("/uploads/".length());
        assertThat(Files.isRegularFile(tempDir.resolve(key))).isTrue();
    }

    @Test
    void storeWritesToS3OnlyWhenEnabled() throws IOException {
        S3ObjectStore s3ObjectStore = mock(S3ObjectStore.class);
        MediaStorageService service = new MediaStorageService(localDiskObjectStore, provider(s3ObjectStore));

        StorageService.StoredFile stored = service.store(png("shot.png"), "gallery");

        String key = stored.publicPath().substring("/uploads/".length());
        verify(s3ObjectStore).put(anyString(), any(), anyLong(), anyString());
        assertThat(Files.exists(tempDir.resolve(key))).isFalse();
    }

    @Test
    void storeFallsBackToDiskWhenS3PutThrows() throws IOException {
        S3ObjectStore s3ObjectStore = mock(S3ObjectStore.class);
        doThrow(new IOException("s3 down")).when(s3ObjectStore).put(anyString(), any(), anyLong(), anyString());
        MediaStorageService service = new MediaStorageService(localDiskObjectStore, provider(s3ObjectStore));

        StorageService.StoredFile stored = service.store(png("shot.png"), "gallery");

        assertThat(stored.publicPath()).startsWith("/uploads/gallery/");
        String key = stored.publicPath().substring("/uploads/".length());
        verify(s3ObjectStore).put(anyString(), any(), anyLong(), anyString());
        assertThat(Files.isRegularFile(tempDir.resolve(key))).isTrue();
    }

    @Test
    void deleteRemovesFromDiskAndS3WhenEnabled() throws IOException {
        S3ObjectStore s3ObjectStore = mock(S3ObjectStore.class);
        MediaStorageService service = new MediaStorageService(localDiskObjectStore, provider(s3ObjectStore));
        Path diskFile = tempDir.resolve("gallery/sample.png");
        Files.createDirectories(diskFile.getParent());
        Files.write(diskFile, PIXEL_PNG);

        service.deleteIfPresent("/uploads/gallery/sample.png");

        assertThat(Files.exists(diskFile)).isFalse();
        verify(s3ObjectStore).deleteIfPresent("gallery/sample.png");
    }

    @Test
    void deleteFailsWhenS3DeleteThrows() throws IOException {
        S3ObjectStore s3ObjectStore = mock(S3ObjectStore.class);
        doThrow(new IOException("s3 delete failed")).when(s3ObjectStore).deleteIfPresent("gallery/sample.png");
        MediaStorageService service = new MediaStorageService(localDiskObjectStore, provider(s3ObjectStore));
        Path diskFile = tempDir.resolve("gallery/sample.png");
        Files.createDirectories(diskFile.getParent());
        Files.write(diskFile, PIXEL_PNG);

        assertThatThrownBy(() -> service.deleteIfPresent("/uploads/gallery/sample.png"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Unable to delete image file");
        assertThat(Files.exists(diskFile)).isTrue();
    }

    private static MockMultipartFile png(String filename) {
        return new MockMultipartFile("file", filename, "image/png", PIXEL_PNG);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<S3ObjectStore> provider(S3ObjectStore store) {
        ObjectProvider<S3ObjectStore> objectProvider = mock(ObjectProvider.class);
        when(objectProvider.getIfAvailable()).thenReturn(store);
        return objectProvider;
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<S3ObjectStore> emptyProvider() {
        ObjectProvider<S3ObjectStore> objectProvider = mock(ObjectProvider.class);
        when(objectProvider.getIfAvailable()).thenReturn(null);
        return objectProvider;
    }
}
