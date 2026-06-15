package com.paymentorchestrator.exception;

public class GatewayNotFoundException extends RuntimeException {

    public GatewayNotFoundException(String message) {
        super(message);
    }
}
