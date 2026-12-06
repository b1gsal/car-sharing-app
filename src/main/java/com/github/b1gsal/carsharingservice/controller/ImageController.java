package com.github.b1gsal.carsharingservice.controller;

import com.github.b1gsal.carsharingservice.exception.EntityNotFoundException;
import com.github.b1gsal.carsharingservice.storage.ImageStorage;
import com.github.b1gsal.carsharingservice.storage.StoredImage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Images", description = "Public access to uploaded car images")
@RequiredArgsConstructor
@RestController
public class ImageController {
    /**
     * Keys are random and never reused, so a stored image can be cached for good.
     */
    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofDays(365))
            .cachePublic()
            .immutable();

    private final ImageStorage imageStorage;

    @Operation(summary = "Get image", description = "Serves an uploaded car image by its key")
    @GetMapping("/images/{key}")
    public ResponseEntity<Resource> getImage(@PathVariable String key) {
        StoredImage image = imageStorage.load(key)
                .orElseThrow(() -> new EntityNotFoundException("Can't find image " + key));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.type().mediaType()))
                .contentLength(image.size())
                .cacheControl(CACHE)
                .body(image.content());
    }
}
