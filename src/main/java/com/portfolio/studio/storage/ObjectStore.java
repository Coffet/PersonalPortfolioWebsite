package com.portfolio.studio.storage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/**
 * Low-level pluggable object storage backend for uploaded media keys.
 */
public interface ObjectStore {

    /**
     * Stores object bytes under the specified key.
     *
     * @param key           the validated relative object key
     * @param content       the object content stream
     * @param contentLength the content length in bytes
     * @param contentType   the MIME content type
     * @throws IOException if storing the object fails
     */
    void put(String key, InputStream content, long contentLength, String contentType) throws IOException;

    /**
     * Retrieves an object and its metadata for the specified key.
     *
     * @param key the relative object key
     * @return the stored object, or empty if absent or invalid
     * @throws IOException if reading the object fails
     */
    Optional<StoredObject> get(String key) throws IOException;

    /**
     * Checks whether an object exists for the specified key.
     *
     * @param key the relative object key
     * @return {@code true} if present, {@code false} otherwise
     * @throws IOException if checking existence fails
     */
    boolean exists(String key) throws IOException;

    /**
     * Deletes the object identified by the key if it exists.
     *
     * @param key the relative object key
     * @throws IOException if deletion fails
     */
    void deleteIfPresent(String key) throws IOException;

    record StoredObject(InputStream content, long contentLength, String contentType) {
    }
}
