package com.paymentorchestrator.exception;

public class GatewayException extends RuntimeException {

    private final String traceId;
    private final String gatewayName;

    public GatewayException(String message, String traceId, String gatewayName) {
        super(message);
        this.traceId = traceId;
        this.gatewayName = gatewayName;
    }

    public String getTraceId() {
        return traceId;
    }

    public String getGatewayName() {
        return gatewayName;
    }
}
