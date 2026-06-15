package com.paymentorchestrator.webhook;

import com.paymentorchestrator.entity.WebhookQueue;
import java.util.List;
import java.util.Map;

public interface WebhookService {
    void processWebhook(String provider, String payload, String signatureHeader);
    
    void processPendingRetries();
    
    List<WebhookQueue> getQueuedEvents();
    
    Map<String, Object> getWebhookStats();
}
