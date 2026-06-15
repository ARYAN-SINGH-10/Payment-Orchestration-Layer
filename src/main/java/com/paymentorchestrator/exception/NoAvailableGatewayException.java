package com.paymentorchestrator.exception;

public class NoAvailableGatewayException extends RuntimeException {

    public NoAvailableGatewayException(String message) {
        super(message);
    }
}
