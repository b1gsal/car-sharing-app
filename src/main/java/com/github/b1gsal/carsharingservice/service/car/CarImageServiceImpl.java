package com.github.b1gsal.carsharingservice.service.car;

import com.github.b1gsal.carsharingservice.dto.car.CarResponseDto;
import com.github.b1gsal.carsharingservice.exception.EntityNotFoundException;
import com.github.b1gsal.carsharingservice.exception.ImageTooLargeException;
import com.github.b1gsal.carsharingservice.exception.UnsupportedImageTypeException;
import com.github.b1gsal.carsharingservice.mapper.CarMapper;
import com.github.b1gsal.carsharingservice.model.Car;
import com.github.b1gsal.carsharingservice.repository.car.CarRepository;
import com.github.b1gsal.carsharingservice.storage.ImageStorage;
import com.github.b1gsal.carsharingservice.storage.ImageStorageException;
import com.github.b1gsal.carsharingservice.storage.ImageType;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class CarImageServiceImpl implements CarImageService {
    public static final String UNSUPPORTED_TYPE_MESSAGE =
            "Only JPEG, PNG and WebP images are supported.";

    private final CarRepository carRepository;
    private final CarMapper carMapper;
    private final ImageStorage imageStorage;

    @Value("${app.images.max-size:5MB}")
    private DataSize maxSize;

    @Transactional
    @Override
    public CarResponseDto uploadImage(Long carId, MultipartFile file) {
        Car car = findCar(carId);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Choose an image to upload.");
        }
        // Spring's multipart limit rejects big requests first; this keeps the rule in one
        // place for every caller (and for MockMvc, which skips multipart limits).
        if (file.getSize() > maxSize.toBytes()) {
            throw new ImageTooLargeException(tooLargeMessage(maxSize));
        }
        byte[] content = readBytes(file);
        ImageType type = ImageType.detect(content)
                .orElseThrow(() -> new UnsupportedImageTypeException(UNSUPPORTED_TYPE_MESSAGE));

        String newKey = imageStorage.store(content, type);
        String oldKey = car.getImageFile();
        car.setImageFile(newKey);
        carRepository.save(car);

        // Files are not transactional: drop the old file only once the new key is committed,
        // and drop the new file if the transaction rolls back.
        afterTransaction(
                () -> deleteIfPresent(oldKey),
                () -> imageStorage.delete(newKey));
        return carMapper.toDto(car);
    }

    @Transactional
    @Override
    public CarResponseDto deleteImage(Long carId) {
        Car car = findCar(carId);
        String oldKey = car.getImageFile();
        if (oldKey != null) {
            car.setImageFile(null);
            carRepository.save(car);
            afterTransaction(() -> imageStorage.delete(oldKey), () -> { });
        }
        return carMapper.toDto(car);
    }

    public static String tooLargeMessage(DataSize maxSize) {
        return "Images can be at most " + maxSize.toMegabytes() + " MB.";
    }

    private Car findCar(Long carId) {
        return carRepository.findById(carId).orElseThrow(
                () -> new EntityNotFoundException("Can't find car with id " + carId));
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new ImageStorageException("Can't read uploaded image", e);
        }
    }

    private void deleteIfPresent(String key) {
        if (key != null) {
            imageStorage.delete(key);
        }
    }

    private static void afterTransaction(Runnable onCommit, Runnable onRollback) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            onCommit.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    onCommit.run();
                } else {
                    onRollback.run();
                }
            }
        });
    }
}
