package com.mentormarketplace.media;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.MediaStorageProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class LocalMediaStorageService implements MediaStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalMediaStorageService.class);

    private final Path root;

    public LocalMediaStorageService(MediaStorageProperties properties) {
        this.root = Path.of(properties.storagePath()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
            log.info("Mentor media storage root: {}", this.root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create media storage directory: " + this.root, e);
        }
    }

    @Override
    public void store(String storageKey, InputStream content, long contentLength) {
        Path target = resolvePath(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Path tmp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            try {
                try (OutputStream out = Files.newOutputStream(tmp)) {
                    content.transferTo(out);
                }
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException moveEx) {
                try {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    Files.deleteIfExists(tmp);
                    throw e;
                }
            }
        } catch (IOException e) {
            throw new BadRequestException("Failed to store media file");
        }
    }

    @Override
    public InputStream open(String storageKey) {
        Path path = resolvePath(storageKey);
        if (!Files.isRegularFile(path)) {
            throw new ResourceNotFoundException("Media file not found");
        }
        try {
            return Files.newInputStream(path);
        } catch (IOException e) {
            throw new ResourceNotFoundException("Media file not found");
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolvePath(storageKey));
        } catch (IOException e) {
            log.warn("Failed to delete media key {}: {}", storageKey, e.getMessage());
        }
    }

    @Override
    public boolean exists(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return false;
        }
        return Files.isRegularFile(resolvePath(storageKey));
    }

    @Override
    public Path resolvePath(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new BadRequestException("Invalid storage key");
        }
        String normalized = storageKey.replace('\\', '/').trim();
        if (normalized.startsWith("/") || normalized.contains("..")) {
            throw new BadRequestException("Invalid storage key");
        }
        Path resolved = root.resolve(normalized).normalize();
        if (!resolved.startsWith(root)) {
            throw new BadRequestException("Invalid storage key");
        }
        return resolved;
    }
}
