package com.portfolio.studio.controller;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import com.portfolio.studio.storage.LocalDiskObjectStore;
import com.portfolio.studio.storage.ObjectKeyValidator;
import com.portfolio.studio.storage.ObjectStore;
import com.portfolio.studio.storage.S3ObjectStore;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves uploaded media assets at {@code /uploads/**} with dual-read support across local disk and S3.
 */
@RestController
public class UploadController {

    private static final Logger log = LoggerFactory.getLogger(UploadController.class);

    private final LocalDiskObjectStore localDiskObjectStore;
    private final S3ObjectStore s3ObjectStore;

    public UploadController(
        LocalDiskObjectStore localDiskObjectStore,
        ObjectProvider<S3ObjectStore> s3ObjectStoreProvider
    ) {
        this.localDiskObjectStore = localDiskObjectStore;
        this.s3ObjectStore = s3ObjectStoreProvider.getIfAvailable();
    }

    /**
     * Serves a validated uploaded object from the configured object stores.
     *
     * <p>Local disk is checked first, then the S3-compatible store on a disk miss.
     * Missing objects return 404; S3 read failures return 503 so clients can retry.</p>
     *
     * @param request the HTTP request containing the uploaded object's path
     * @return the object stream with immutable cache headers, 404 when missing, or 503 on S3 I/O error
     * @throws IOException if the local object stream cannot be opened
     */
    @GetMapping("/uploads/**")
    public ResponseEntity<InputStreamResource> getUpload(HttpServletRequest request) throws IOException {
        Optional<String> key = extractKey(request);
        if (key.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Optional<ObjectStore.StoredObject> stored = localDiskObjectStore.get(key.get());
        if (stored.isEmpty() && s3ObjectStore != null) {
            try {
                stored = s3ObjectStore.get(key.get());
            } catch (IOException exception) {
                String safeKey = key.get().replace('\r', '_').replace('\n', '_');
                log.warn("S3 read failed for {}.", safeKey, exception);
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
            }
        }
        if (stored.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ObjectStore.StoredObject object = stored.get();
        MediaType mediaType = parseMediaType(object.contentType());
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
            .contentType(mediaType)
            // Filenames are UUIDs, so a long immutable cache is safe and avoids re-downloading
            // the same picture when the gallery viewer opens.
            .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        if (object.contentLength() >= 0) {
            builder.contentLength(object.contentLength());
        }
        return builder.body(new InputStreamResource(object.content()));
    }

    private static Optional<String> extractKey(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String prefix = request.getContextPath() + "/uploads/";
        if (uri == null || !uri.startsWith(prefix)) {
            return Optional.empty();
        }
        String decoded = URLDecoder.decode(uri.substring(prefix.length()), StandardCharsets.UTF_8);
        return ObjectKeyValidator.parse(decoded);
    }

    private static MediaType parseMediaType(String contentType) {
        try {
            if (contentType != null && !contentType.isBlank()) {
                return MediaType.parseMediaType(contentType);
            }
        } catch (Exception ignored) {
            // Fall through to a safe default.
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
