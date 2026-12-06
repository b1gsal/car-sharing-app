package com.github.b1gsal.carsharingservice.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LocalImageStorageTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

    @TempDir
    Path root;

    private LocalImageStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalImageStorage(root.toString());
    }

    @Test
    @DisplayName("Store - should save under a random UUID key with the type's extension")
    void store_validContent_shouldUseGeneratedKey() throws IOException {
        String key = storage.store(PNG, ImageType.PNG);

        assertThat(key).matches("[0-9a-f-]{36}\\.png");
        assertThat(Files.readAllBytes(root.resolve(key))).isEqualTo(PNG);
        assertThat(storage.store(PNG, ImageType.PNG)).isNotEqualTo(key);
    }

    @Test
    @DisplayName("Store - should leave no temporary files behind")
    void store_shouldNotLeaveTempFiles() throws IOException {
        storage.store(PNG, ImageType.PNG);

        try (var files = Files.list(root)) {
            assertThat(files).hasSize(1);
        }
    }

    @Test
    @DisplayName("Load - stored key - should return content, type and size")
    void load_storedKey_shouldReturnImage() throws IOException {
        String key = storage.store(PNG, ImageType.PNG);

        StoredImage image = storage.load(key).orElseThrow();

        assertThat(image.type()).isEqualTo(ImageType.PNG);
        assertThat(image.size()).isEqualTo(PNG.length);
        assertThat(image.content().getContentAsByteArray()).isEqualTo(PNG);
    }

    @Test
    @DisplayName("Load - unknown but well-formed key - should be empty")
    void load_unknownKey_shouldBeEmpty() {
        assertThat(storage.load("3f2c8a1e-0000-4000-8000-000000000000.png")).isEmpty();
    }

    @ParameterizedTest
    @DisplayName("Load - malformed or traversal keys - should be empty")
    @ValueSource(strings = {
            "../secret.png",
            "..%2Fsecret.png",
            "/etc/passwd",
            "sub/3f2c8a1e-0000-4000-8000-000000000000.png",
            "3f2c8a1e-0000-4000-8000-000000000000.png/../../x.png",
            "3f2c8a1e-0000-4000-8000-000000000000.exe",
            "",
    })
    void load_invalidKey_shouldBeEmpty(String key) {
        assertThat(storage.load(key)).isEmpty();
    }

    @Test
    @DisplayName("Load - file outside the root with a valid-looking name - should not be reachable")
    void load_fileOutsideRoot_shouldNotBeReachable() throws IOException {
        Path outside = root.getParent().resolve("3f2c8a1e-0000-4000-8000-000000000001.png");
        Files.write(outside, PNG);
        try {
            Optional<StoredImage> loaded = storage.load("../" + outside.getFileName());
            assertThat(loaded).isEmpty();
        } finally {
            Files.deleteIfExists(outside);
        }
    }

    @Test
    @DisplayName("Delete - should remove the file; unknown keys are ignored")
    void delete_shouldRemoveFile() {
        String key = storage.store(PNG, ImageType.PNG);

        storage.delete(key);
        storage.delete(key);
        storage.delete("../../etc/passwd");

        assertThat(Files.exists(root.resolve(key))).isFalse();
    }
}
