package com.github.b1gsal.carsharingservice.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;

/**
 * Keeps images as files in one flat directory ({@code app.images.dir}).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.images.storage", havingValue = "local", matchIfMissing = true)
public class LocalImageStorage implements ImageStorage {
    private static final Pattern KEY_PATTERN = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)$");

    private final Path root;

    public LocalImageStorage(@Value("${app.images.dir:./data/images}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new ImageStorageException("Can't create image directory " + root, e);
        }
    }

    @Override
    public String store(byte[] content, ImageType type) {
        String key = UUID.randomUUID() + "." + type.extension();
        Path target = root.resolve(key);
        try {
            // Write to a temp file first so readers never see a half-written image.
            Path temp = Files.createTempFile(root, "upload-", ".tmp");
            try {
                Files.write(temp, content);
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
            return key;
        } catch (IOException e) {
            throw new ImageStorageException("Can't save image", e);
        }
    }

    @Override
    public Optional<StoredImage> load(String key) {
        return resolve(key)
                .filter(Files::isRegularFile)
                .flatMap(path -> {
                    try {
                        ImageType type = ImageType.fromExtension(extensionOf(key)).orElseThrow();
                        return Optional.of(new StoredImage(
                                new FileSystemResource(path), type, Files.size(path)));
                    } catch (IOException e) {
                        log.warn("Can't read image {}", key, e);
                        return Optional.empty();
                    }
                });
    }

    @Override
    public void delete(String key) {
        resolve(key).ifPresent(path -> {
            try {
                Files.deleteIfExists(path);
            } catch (IOException e) {
                log.warn("Can't delete image {}", key, e);
            }
        });
    }

    /**
     * Only well-formed keys inside the root directory resolve; everything else is unknown.
     */
    private Optional<Path> resolve(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            return Optional.empty();
        }
        Path path = root.resolve(key).normalize();
        if (!root.equals(path.getParent())) {
            return Optional.empty();
        }
        return Optional.of(path);
    }

    private static String extensionOf(String key) {
        Matcher matcher = KEY_PATTERN.matcher(key);
        return matcher.matches() ? matcher.group(1) : "";
    }
}
