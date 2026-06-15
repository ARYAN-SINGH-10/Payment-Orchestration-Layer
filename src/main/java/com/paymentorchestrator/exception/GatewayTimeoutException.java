package com.paymentorchestrator.exception;

public class GatewayTimeoutException extends GatewayException {

    public GatewayTimeoutException(String message, String traceId, String gatewayName) {
        super(message, traceId, gatewayName);
    }
}
