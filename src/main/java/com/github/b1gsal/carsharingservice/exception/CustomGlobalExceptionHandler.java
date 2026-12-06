package com.github.b1gsal.carsharingservice.exception;

import com.github.b1gsal.carsharingservice.service.car.CarImageServiceImpl;
import com.github.b1gsal.carsharingservice.storage.ImageStorageException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class CustomGlobalExceptionHandler {
    @Value("${app.images.max-size:5MB}")
    private DataSize maxImageSize;

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationException(
            MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> {
            String objectName = error.getField();
            String defaultMessage = error.getDefaultMessage();
            errors.put(objectName, defaultMessage);
        });
        exception.getBindingResult().getGlobalErrors().forEach(error -> {
            errors.put(error.getObjectName(), error.getDefaultMessage());
        });
        return new ResponseEntity<>(errors, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<String> handleEntityNotFoundException(
            EntityNotFoundException exception) {
        return new ResponseEntity<>(exception.getMessage(), HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(RegistrationException.class)
    public ResponseEntity<String> handleRegistrationException(
            RegistrationException exception) {
        return new ResponseEntity<>(exception.getMessage(),
                HttpStatus.CONFLICT);
    }

    @ExceptionHandler(UnsupportedImageTypeException.class)
    public ResponseEntity<String> handleUnsupportedImageType(
            UnsupportedImageTypeException exception) {
        return new ResponseEntity<>(exception.getMessage(), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @ExceptionHandler(ImageTooLargeException.class)
    public ResponseEntity<String> handleImageTooLarge(ImageTooLargeException exception) {
        return new ResponseEntity<>(exception.getMessage(), HttpStatus.CONTENT_TOO_LARGE);
    }

    /**
     * Raised by Spring's multipart parser before the request reaches a controller.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<String> handleMaxUploadSize(MaxUploadSizeExceededException exception) {
        return new ResponseEntity<>(CarImageServiceImpl.tooLargeMessage(maxImageSize),
                HttpStatus.CONTENT_TOO_LARGE);
    }

    @ExceptionHandler(ImageStorageException.class)
    public ResponseEntity<String> handleImageStorage(ImageStorageException exception) {
        return new ResponseEntity<>("The image couldn't be saved. Try again.",
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @ExceptionHandler(CarInUseException.class)
    public ResponseEntity<String> handleCarInUseException(CarInUseException exception) {
        return new ResponseEntity<>(exception.getMessage(), HttpStatus.CONFLICT);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<String> handleBadCredentialsException(
            BadCredentialsException exception) {
        return new ResponseEntity<>("Invalid email or password",
                HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(RentalException.class)
    public ResponseEntity<String> handleRentalException(
            RentalException exception) {
        return new ResponseEntity<>(exception.getMessage(),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgumentException(
            IllegalArgumentException exception) {
        return new ResponseEntity<>(exception.getMessage(),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(PaymentException.class)
    public ResponseEntity<String> handlePaymentException(
            PaymentException exception) {
        return new ResponseEntity<>(exception.getMessage(),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler({
            InvalidDataAccessApiUsageException.class,
            PropertyReferenceException.class
    })
    public ResponseEntity<String> handleInvalidSortException(Exception exception) {
        return new ResponseEntity<>("Invalid sort property provided", HttpStatus.BAD_REQUEST);
    }
}
