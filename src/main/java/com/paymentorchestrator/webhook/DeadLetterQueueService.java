package com.paymentorchestrator.webhook;

import com.paymentorchestrator.entity.DeadLetterQueue;
import com.paymentorchestrator.entity.WebhookQueue;

import java.util.List;

public interface DeadLetterQueueService {

    void moveToDlq(WebhookQueue queueEvent, String errorMessage);

    void replayEvent(Long dlqId);

    List<DeadLetterQueue> getAllDlqEvents();
}
