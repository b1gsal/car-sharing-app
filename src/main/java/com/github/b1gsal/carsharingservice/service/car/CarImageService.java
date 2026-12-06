package com.github.b1gsal.carsharingservice.service.car;

import com.github.b1gsal.carsharingservice.dto.car.CarResponseDto;
import org.springframework.web.multipart.MultipartFile;

public interface CarImageService {
    CarResponseDto uploadImage(Long carId, MultipartFile file);

    CarResponseDto deleteImage(Long carId);
}
