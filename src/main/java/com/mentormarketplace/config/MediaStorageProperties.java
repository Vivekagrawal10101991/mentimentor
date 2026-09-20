package com.mentormarketplace.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.media")
public record MediaStorageProperties(
        /** Absolute or relative directory for mentor media files (not under the source tree). */
        String storagePath,
        /** Maximum accepted upload size in bytes (default 100 MiB). */
        long maxFileBytes
) {
    public MediaStorageProperties {
        storagePath = storagePath == null || storagePath.isBlank()
                ? "data/mentor-media"
                : storagePath.trim();
        if (maxFileBytes <= 0) {
            maxFileBytes = 100L * 1024L * 1024L;
        }
    }
}
