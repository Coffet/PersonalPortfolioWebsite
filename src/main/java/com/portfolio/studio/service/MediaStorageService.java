package com.portfolio.studio.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.imageio.ImageIO;

import com.portfolio.studio.storage.LocalDiskObjectStore;
import com.portfolio.studio.storage.ObjectKeyValidator;
import com.portfolio.studio.storage.S3ObjectStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * Default {@link StorageService} routing validated CMS uploads to S3 when configured,
 * with automatic fallback to local disk.
 */
@Service
public class MediaStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(MediaStorageService.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webp", "gif");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
        "image/png",
        "image/jpeg",
        "image/webp",
        "image/gif"
    );

    private final LocalDiskObjectStore localDiskObjectStore;
    private final S3ObjectStore s3ObjectStore;

    public MediaStorageService(
        LocalDiskObjectStore localDiskObjectStore,
        ObjectProvider<S3ObjectStore> s3ObjectStoreProvider
    ) {
        this.localDiskObjectStore = localDiskObjectStore;
        this.s3ObjectStore = s3ObjectStoreProvider.getIfAvailable();
    }

    @Override
    public StoredFile store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please choose an image to upload.");
        }

        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename());
        String extension = getExtension(originalFilename);
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);

        if (!ALLOWED_EXTENSIONS.contains(extension) || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Only PNG, JPG, JPEG, WEBP, and GIF images are allowed.");
        }

        validateImage(file);

        String storedFilename = UUID.randomUUID() + "." + extension;
        String key = ObjectKeyValidator.requireValid(folder + "/" + storedFilename);

        if (s3ObjectStore != null) {
            try (InputStream inputStream = file.getInputStream()) {
                s3ObjectStore.put(key, inputStream, file.getSize(), contentType);
                return new StoredFile("/uploads/" + key, originalFilename);
            } catch (IOException exception) {
                log.warn("S3 put failed for {}; storing on local disk instead.", key, exception);
            }
        }

        try (InputStream inputStream = file.getInputStream()) {
            localDiskObjectStore.put(key, inputStream, file.getSize(), contentType);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to store image file.", exception);
        }

        return new StoredFile("/uploads/" + key, originalFilename);
    }

    @Override
    public void deleteIfPresent(String publicPath) {
        if (!StringUtils.hasText(publicPath) || !publicPath.startsWith("/uploads/")) {
            return;
        }

        Optional<String> key = ObjectKeyValidator.parse(publicPath.substring("/uploads/".length()));
        if (key.isEmpty()) {
            return;
        }
        try {
            if (s3ObjectStore != null) {
                s3ObjectStore.deleteIfPresent(key.get());
            }
            localDiskObjectStore.deleteIfPresent(key.get());
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to delete image file.", exception);
        }
    }

    @Override
    public List<StoredFile> storeAll(MultipartFile[] files, String folder) {
        if (files == null || files.length == 0) {
            return List.of();
        }

        return java.util.Arrays.stream(files)
            .filter(file -> file != null && !file.isEmpty())
            .map(file -> store(file, folder))
            .toList();
    }

    private void validateImage(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            BufferedImage bufferedImage = ImageIO.read(inputStream);
            if (bufferedImage == null) {
                throw new IllegalArgumentException("Uploaded file is not a readable image.");
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Uploaded image could not be validated.", exception);
        }
    }

    private String getExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDot + 1).toLowerCase(Locale.ROOT);
    }
}
