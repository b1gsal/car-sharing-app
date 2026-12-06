package com.github.b1gsal.carsharingservice.exception;

public class CarInUseException extends RuntimeException {
    public CarInUseException(String message) {
        super(message);
    }
}
