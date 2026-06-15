package com.paymentorchestrator.webhook;

import com.paymentorchestrator.entity.TransactionStatus;

public class WebhookProcessingResult {
    private final String eventId;
    private final String provider;
    private final String eventType;
    private final String gatewayReferenceId;
    private final String merchantOrderId;
    private final TransactionStatus targetStatus;
    private final String reason;

    public WebhookProcessingResult(
            String eventId,
            String provider,
            String eventType,
            String gatewayReferenceId,
            String merchantOrderId,
            TransactionStatus targetStatus,
            String reason) {
        this.eventId = eventId;
        this.provider = provider;
        this.eventType = eventType;
        this.gatewayReferenceId = gatewayReferenceId;
        this.merchantOrderId = merchantOrderId;
        this.targetStatus = targetStatus;
        this.reason = reason;
    }

    public String getEventId() {
        return eventId;
    }

    public String getProvider() {
        return provider;
    }

    public String getEventType() {
        return eventType;
    }

    public String getGatewayReferenceId() {
        return gatewayReferenceId;
    }

    public String getMerchantOrderId() {
        return merchantOrderId;
    }

    public TransactionStatus getTargetStatus() {
        return targetStatus;
    }

    public String getReason() {
        return reason;
    }
}
