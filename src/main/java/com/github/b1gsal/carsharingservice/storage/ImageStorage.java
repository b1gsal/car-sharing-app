package com.github.b1gsal.carsharingservice.storage;

import java.util.Optional;

/**
 * Stores image bytes under opaque, server-generated keys.
 *
 * <p>Callers never pass user-supplied file names: {@link #store} picks the key. Implementations
 * must treat any key they did not generate as unknown, so lookups by arbitrary strings
 * (for example path traversal attempts) simply return empty.
 *
 * <p>The active implementation is chosen with {@code app.images.storage}
 * ({@code local} by default); another backend such as S3 can be added as a new bean
 * conditional on a different value.
 */
public interface ImageStorage {

    /**
     * Saves the content and returns the generated key, e.g. {@code 3f2c...e1.png}.
     */
    String store(byte[] content, ImageType type);

    /**
     * Loads an image by key; empty when the key is unknown or not a valid key.
     */
    Optional<StoredImage> load(String key);

    /**
     * Deletes an image; unknown keys are ignored.
     */
    void delete(String key);
}
