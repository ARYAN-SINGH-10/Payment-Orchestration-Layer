package com.paymentorchestrator.exception;

public class GatewayUnavailableException extends GatewayException {

    public GatewayUnavailableException(String message, String traceId, String gatewayName) {
        super(message, traceId, gatewayName);
    }
}
