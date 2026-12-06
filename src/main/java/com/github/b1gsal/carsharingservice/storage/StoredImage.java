package com.github.b1gsal.carsharingservice.storage;

import org.springframework.core.io.Resource;

public record StoredImage(Resource content, ImageType type, long size) {
}
