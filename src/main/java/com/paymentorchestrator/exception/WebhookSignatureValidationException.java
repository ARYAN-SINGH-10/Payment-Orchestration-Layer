package com.paymentorchestrator.exception;

public class WebhookSignatureValidationException extends RuntimeException {
    public WebhookSignatureValidationException(String message) {
        super(message);
    }
}
