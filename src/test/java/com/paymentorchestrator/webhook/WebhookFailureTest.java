package com.paymentorchestrator.webhook;

import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.repository.WebhookQueueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "gateway.simulation-enabled=false"
})
public class WebhookFailureTest {

    @Autowired
    private WebhookService webhookService;

    @Autowired
    private WebhookQueueRepository webhookQueueRepository;

    @Autowired
    private DeadLetterQueueService deadLetterQueueService;

    @MockitoBean
    private WebhookProcessor webhookProcessor;

    @BeforeEach
    void setUp() {
        webhookQueueRepository.deleteAll();
    }

    @Test
    void testWebhookFailsAndGoesToDlq() {
        String payload = "dummy";
        
        WebhookProcessingResult mockResult = new WebhookProcessingResult(
            "evt_unknown_123", 
            "stripe", 
            "charge.failed", 
            null, // merchantOrderId
            "pi_unknown_123", 
            com.paymentorchestrator.entity.TransactionStatus.FAILED, 
            "Webhook Test"
        );
        
        org.mockito.Mockito.when(webhookProcessor.process(org.mockito.ArgumentMatchers.eq("stripe"), org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(mockResult);

        org.mockito.Mockito.when(webhookProcessor.parsePayload(org.mockito.ArgumentMatchers.eq("stripe"), org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(mockResult);

        // 1. Initial Processing (Fails because pi_unknown_123 transaction doesn't exist)
        webhookService.processWebhook("stripe", payload, "dummy-signature");

        List<WebhookQueue> queue = webhookQueueRepository.findAll();
        assertEquals(1, queue.size());
        WebhookQueue record = queue.get(0);
        
        // Status should be RETRYING and count = 1
        assertEquals("RETRYING", record.getStatus());
        assertEquals(1, record.getRetryCount());

        // 2. First Retry (Fails)
        // Force nextAttemptAt to past so it picks it up
        record.setNextAttemptAt(java.time.Instant.now().minusSeconds(10));
        webhookQueueRepository.save(record);

        webhookService.processPendingRetries();

        record = webhookQueueRepository.findById(record.getId()).get();
        assertEquals("RETRYING", record.getStatus());
        assertEquals(2, record.getRetryCount());

        // 3. Second Retry (Fails, hits max of 3, goes to DLQ)
        record.setNextAttemptAt(java.time.Instant.now().minusSeconds(10));
        webhookQueueRepository.save(record);

        webhookService.processPendingRetries();

        record = webhookQueueRepository.findById(record.getId()).get();
        assertEquals("FAILED_DLQ", record.getStatus());
        assertEquals(3, record.getRetryCount());

        // Verify it was moved to DLQ
        List<com.paymentorchestrator.entity.DeadLetterQueue> dlqEvents = deadLetterQueueService.getAllDlqEvents();
        final String expectedQueueIdStr = record.getId().toString();
        boolean foundInDlq = dlqEvents.stream()
                .anyMatch(dlq -> dlq.getOriginalQueueId().toString().equals(expectedQueueIdStr));
        assertTrue(foundInDlq, "The event should be present in the Dead Letter Queue");
    }
}
