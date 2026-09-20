package com.mentormarketplace.media;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Abstraction over binary media storage. Local filesystem for MVP; swap for S3-compatible later.
 */
public interface MediaStorage {

    /**
     * Stores bytes under a relative storage key. Creates parent directories as needed.
     *
     * @param storageKey relative key (never absolute, never {@code ..})
     * @param content    stream to store (caller closes)
     * @param contentLength known length, or -1 if unknown
     */
    void store(String storageKey, InputStream content, long contentLength);

    /** Opens a readable stream for an existing key. */
    InputStream open(String storageKey);

    /** Deletes if present; no-op if missing. */
    void delete(String storageKey);

    /** Whether an object exists for the key. */
    boolean exists(String storageKey);

    /** Absolute path for diagnostics only — do not expose to clients. */
    Path resolvePath(String storageKey);
}
