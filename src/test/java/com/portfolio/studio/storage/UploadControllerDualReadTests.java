package com.portfolio.studio.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Optional;

import com.portfolio.studio.controller.UploadController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UploadControllerDualReadTests {

    private static final byte[] PIXEL_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    );

    @TempDir
    Path tempDir;

    private S3ObjectStore s3ObjectStore;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalDiskObjectStore localDiskObjectStore = new LocalDiskObjectStore(tempDir);
        s3ObjectStore = mock(S3ObjectStore.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<S3ObjectStore> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(s3ObjectStore);
        mockMvc = MockMvcBuilders.standaloneSetup(new UploadController(localDiskObjectStore, provider)).build();
    }

    @Test
    void servesFromDiskWithoutCallingS3() throws Exception {
        Path diskFile = tempDir.resolve("gallery/on-disk.png");
        Files.createDirectories(diskFile.getParent());
        Files.write(diskFile, PIXEL_PNG);

        mockMvc.perform(get("/uploads/gallery/on-disk.png"))
            .andExpect(status().isOk())
            .andExpect(content().contentType("image/png"))
            .andExpect(header().string("Cache-Control", containsString("immutable")))
            .andExpect(content().bytes(PIXEL_PNG));

        verifyNoInteractions(s3ObjectStore);
    }

    @Test
    void fallsBackToS3OnDiskMiss() throws Exception {
        when(s3ObjectStore.get("gallery/in-s3.png"))
            .thenReturn(Optional.of(new ObjectStore.StoredObject(
                new ByteArrayInputStream(PIXEL_PNG),
                PIXEL_PNG.length,
                "image/png"
            )));

        mockMvc.perform(get("/uploads/gallery/in-s3.png"))
            .andExpect(status().isOk())
            .andExpect(content().contentType("image/png"))
            .andExpect(header().string("Cache-Control", containsString("immutable")))
            .andExpect(content().bytes(PIXEL_PNG));
    }

    @Test
    void returnsServiceUnavailableWhenS3ReadFailsAfterDiskMiss() throws Exception {
        when(s3ObjectStore.get("gallery/down.png")).thenThrow(new IOException("s3 down"));

        mockMvc.perform(get("/uploads/gallery/down.png"))
            .andExpect(status().isServiceUnavailable());
    }

    @Test
    void returnsNotFoundForMissingOrTraversalKeys() throws Exception {
        when(s3ObjectStore.get("gallery/missing.png")).thenReturn(Optional.empty());

        mockMvc.perform(get("/uploads/gallery/missing.png"))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/uploads/../secret.txt"))
            .andExpect(status().isNotFound());
    }
}
