package com.paymentorchestrator.webhook;

import com.paymentorchestrator.audit.AuditService;
import com.paymentorchestrator.entity.DeadLetterQueue;
import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.repository.DeadLetterQueueRepository;
import com.paymentorchestrator.repository.WebhookQueueRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class DeadLetterQueueServiceImpl implements DeadLetterQueueService {

    private static final Logger log = LoggerFactory.getLogger(DeadLetterQueueServiceImpl.class);

    private final DeadLetterQueueRepository deadLetterQueueRepository;
    private final WebhookQueueRepository webhookQueueRepository;
    private final WebhookService webhookService;
    private final AuditService auditService;

    public DeadLetterQueueServiceImpl(
            DeadLetterQueueRepository deadLetterQueueRepository,
            WebhookQueueRepository webhookQueueRepository,
            @Lazy WebhookService webhookService,
            AuditService auditService) {
        this.deadLetterQueueRepository = deadLetterQueueRepository;
        this.webhookQueueRepository = webhookQueueRepository;
        this.webhookService = webhookService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void moveToDlq(WebhookQueue queueEvent, String errorMessage) {
        log.warn("Moving webhook queue event id={} to DLQ. Error: {}", queueEvent.getId(), errorMessage);

        DeadLetterQueue dlq = DeadLetterQueue.builder()
                .eventId(queueEvent.getEventId())
                .provider(queueEvent.getProvider())
                .payload(queueEvent.getPayload())
                .signatureHeader(queueEvent.getSignatureHeader())
                .failedAt(Instant.now())
                .lastError(errorMessage)
                .originalQueueId(queueEvent.getId())
                .build();

        deadLetterQueueRepository.save(dlq);

        queueEvent.setStatus("FAILED_DLQ");
        queueEvent.setLastError(errorMessage);
        webhookQueueRepository.save(queueEvent);

        auditService.log("WEBHOOK_EVENT", queueEvent.getId().toString(), "MOVED_TO_DLQ");
    }

    @Override
    @Transactional
    public void replayEvent(Long dlqId) {
        log.info("Replaying DLQ event id={}", dlqId);
        DeadLetterQueue dlq = deadLetterQueueRepository.findById(dlqId)
                .orElseThrow(() -> new IllegalArgumentException("DLQ event not found with id: " + dlqId));

        try {
            // Process the webhook payload (this runs signature checks and does normal processing)
            webhookService.processWebhook(dlq.getProvider(), dlq.getPayload(), dlq.getSignatureHeader());

            // If success, update the original queue status to COMPLETED
            if (dlq.getOriginalQueueId() != null) {
                webhookQueueRepository.findById(dlq.getOriginalQueueId()).ifPresent(queueEvent -> {
                    queueEvent.setStatus("COMPLETED");
                    queueEvent.setLastError("Replayed successfully from DLQ");
                    webhookQueueRepository.save(queueEvent);
                });
            }

            // Remove from DLQ
            deadLetterQueueRepository.delete(dlq);

            auditService.log("DLQ_EVENT", dlqId.toString(), "REPLAY_SUCCESS");
            log.info("Successfully replayed DLQ event id={}", dlqId);
        } catch (Exception ex) {
            log.error("Failed to replay DLQ event id={}", dlqId, ex);
            auditService.log("DLQ_EVENT", dlqId.toString(), "REPLAY_FAILED: " + ex.getMessage());
            throw new RuntimeException("Replay failed: " + ex.getMessage(), ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeadLetterQueue> getAllDlqEvents() {
        return deadLetterQueueRepository.findAll();
    }
}
