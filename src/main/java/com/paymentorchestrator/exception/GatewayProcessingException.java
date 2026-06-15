package com.paymentorchestrator.exception;

public class GatewayProcessingException extends GatewayException {

    public GatewayProcessingException(String message, String traceId, String gatewayName) {
        super(message, traceId, gatewayName);
    }
}
