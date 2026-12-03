package com.portfolio.studio.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction for storing and removing uploaded CMS media files.
 */
public interface StorageService {

    /**
     * Validates and stores an uploaded image under the specified logical folder.
     *
     * @param file   the uploaded multipart image
     * @param folder the target folder (for example {@code gallery}, {@code blog}, or {@code projects/PJKT_1_img})
     * @return the stored file descriptor containing its public URL path and original filename
     */
    StoredFile store(MultipartFile file, String folder);

    /**
     * Validates and stores all non-empty uploaded images in order.
     *
     * @param files  the uploaded multipart files
     * @param folder the target folder
     * @return the stored file descriptors
     */
    List<StoredFile> storeAll(MultipartFile[] files, String folder);

    /**
     * Deletes a previously stored image identified by its public path when present.
     *
     * @param publicPath the stored public path (for example {@code /uploads/gallery/example.png})
     */
    void deleteIfPresent(String publicPath);

    record StoredFile(String publicPath, String originalFilename) {
    }
}
