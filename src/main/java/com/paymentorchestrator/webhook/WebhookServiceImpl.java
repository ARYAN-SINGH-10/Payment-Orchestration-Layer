package com.paymentorchestrator.webhook;

import com.paymentorchestrator.audit.AuditService;
import com.paymentorchestrator.entity.ProcessedWebhookEvent;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.exception.TransactionNotFoundException;
import com.paymentorchestrator.repository.ProcessedWebhookEventRepository;
import com.paymentorchestrator.repository.TransactionRepository;
import com.paymentorchestrator.repository.WebhookQueueRepository;
import com.paymentorchestrator.statemachine.TransactionStateMachineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class WebhookServiceImpl implements WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookServiceImpl.class);

    private final WebhookProcessor webhookProcessor;
    private final ProcessedWebhookEventRepository processedWebhookEventRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionStateMachineService transactionStateMachineService;
    private final AuditService auditService;
    private final WebhookQueueRepository webhookQueueRepository;
    private final DeadLetterQueueService deadLetterQueueService;

    public WebhookServiceImpl(
            WebhookProcessor webhookProcessor,
            ProcessedWebhookEventRepository processedWebhookEventRepository,
            TransactionRepository transactionRepository,
            TransactionStateMachineService transactionStateMachineService,
            AuditService auditService,
            WebhookQueueRepository webhookQueueRepository,
            @Lazy DeadLetterQueueService deadLetterQueueService) {
        this.webhookProcessor = webhookProcessor;
        this.processedWebhookEventRepository = processedWebhookEventRepository;
        this.transactionRepository = transactionRepository;
        this.transactionStateMachineService = transactionStateMachineService;
        this.auditService = auditService;
        this.webhookQueueRepository = webhookQueueRepository;
        this.deadLetterQueueService = deadLetterQueueService;
    }

    @Override
    @Transactional
    public void processWebhook(String provider, String payload, String signatureHeader) {
        // 1. Process and validate webhook signature/payload (runs synchronously)
        WebhookProcessingResult result = webhookProcessor.process(provider, payload, signatureHeader);

        // 2. Duplicate detection in processed events
        Optional<ProcessedWebhookEvent> existingEvent = processedWebhookEventRepository.findByEventId(result.getEventId());
        if (existingEvent.isPresent()) {
            log.info("Duplicate webhook event skipped (already processed). Provider={}, EventId={}", provider, result.getEventId());
            return;
        }

        // 3. Duplicate detection in queue
        Optional<WebhookQueue> existingQueueRecord = webhookQueueRepository.findByEventId(result.getEventId());
        if (existingQueueRecord.isPresent()) {
            WebhookQueue queueRecord = existingQueueRecord.get();
            if ("COMPLETED".equals(queueRecord.getStatus())) {
                log.info("Duplicate webhook event skipped (already completed in queue). Provider={}, EventId={}", provider, result.getEventId());
                return;
            }
            log.info("Webhook event already queued with status={}. Skipping queuing. Provider={}, EventId={}",
                    queueRecord.getStatus(), provider, result.getEventId());
            return;
        }

        // 4. Create durability record in WebhookQueue
        WebhookQueue queueEvent = WebhookQueue.builder()
                .eventId(result.getEventId())
                .provider(provider)
                .payload(payload)
                .signatureHeader(signatureHeader)
                .retryCount(0)
                .status("PENDING")
                .nextAttemptAt(Instant.now())
                .build();

        queueEvent = webhookQueueRepository.saveAndFlush(queueEvent);
        log.info("Queued incoming webhook event id={} provider={}, eventId={}", queueEvent.getId(), provider, result.getEventId());

        // 5. Attempt immediate synchronous execution
        try {
            executeQueueEvent(queueEvent, result);
        } catch (Exception ex) {
            log.warn("Synchronous processing failed for webhook event id={}, scheduling for retry. Error: {}",
                    queueEvent.getId(), ex.getMessage());

            // Convert to RETRYING status, increment retry count (initial failure makes retryCount = 1)
            queueEvent.setStatus("RETRYING");
            queueEvent.setRetryCount(1);
            queueEvent.setNextAttemptAt(Instant.now().plusSeconds(1)); // 1s backoff for first retry
            queueEvent.setLastError(ex.getMessage());
            webhookQueueRepository.save(queueEvent);

            String queueEventIdStr = queueEvent.getId() != null ? queueEvent.getId().toString() : "(unsaved)";
            auditService.log("WEBHOOK_EVENT", queueEventIdStr, "RETRY_SCHEDULED: " + ex.getMessage());
        }
    }

    @Override
    @Transactional
    public void processPendingRetries() {
        List<WebhookQueue> pendingRetries = webhookQueueRepository.findByStatusInAndNextAttemptAtLessThanEqual(
                List.of("PENDING", "RETRYING"), Instant.now()
        );

        if (pendingRetries.isEmpty()) {
            return;
        }

        log.info("Found {} pending/retrying webhook events for execution", pendingRetries.size());

        for (WebhookQueue record : pendingRetries) {
            try {
                // Parse payload WITHOUT re-validating the signature.
                // Signature was already validated when the event was first received.
                // Re-validating from a stored record would always fail because the
                // original HTTP request-level context (timestamp, etc.) is gone.
                WebhookProcessingResult result = webhookProcessor.parsePayload(
                        record.getProvider(), record.getPayload()
                );

                // Execute the business logic
                executeQueueEvent(record, result);
            } catch (Exception ex) {
                log.error("Retry failed for webhook event id={}, retryCount={}", record.getId(), record.getRetryCount(), ex);

                int nextRetry = record.getRetryCount() + 1;
                record.setRetryCount(nextRetry);
                record.setLastError(ex.getMessage());

                if (nextRetry >= 3) {
                    // Permanently failed (maximum 3 retries hit)
                    record.setStatus("FAILED_DLQ");
                    webhookQueueRepository.save(record);
                    deadLetterQueueService.moveToDlq(record, ex.getMessage());
                } else {
                    // Exponential backoff: 1s -> 2s -> 4s
                    int backoffSeconds = 1 << (nextRetry - 1); // 2^(nextRetry-1): 1s, 2s, 4s
                    record.setStatus("RETRYING");
                    record.setNextAttemptAt(Instant.now().plusSeconds(backoffSeconds));
                    webhookQueueRepository.save(record);
                    auditService.log("WEBHOOK_EVENT", record.getId().toString(), "RETRY_SCHEDULED: " + ex.getMessage());
                }
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<WebhookQueue> getQueuedEvents() {
        return webhookQueueRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getWebhookStats() {
        List<WebhookQueue> allEvents = webhookQueueRepository.findAll();

        long pending = allEvents.stream().filter(e -> "PENDING".equals(e.getStatus())).count();
        long retrying = allEvents.stream().filter(e -> "RETRYING".equals(e.getStatus())).count();
        long completed = allEvents.stream().filter(e -> "COMPLETED".equals(e.getStatus())).count();
        long failedDlq = allEvents.stream().filter(e -> "FAILED_DLQ".equals(e.getStatus())).count();

        long dlqCount = deadLetterQueueService.getAllDlqEvents().size();

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalQueued", allEvents.size());
        stats.put("pending", pending);
        stats.put("retrying", retrying);
        stats.put("completed", completed);
        stats.put("failedDlq", failedDlq);
        stats.put("dlqCount", dlqCount);

        return stats;
    }

    private void executeQueueEvent(WebhookQueue queueRecord, WebhookProcessingResult result) {
        // Find transaction
        Transaction transaction = null;
        if (result.getGatewayReferenceId() != null && !result.getGatewayReferenceId().trim().isEmpty()) {
            transaction = transactionRepository.findByGatewayReferenceId(result.getGatewayReferenceId()).orElse(null);
        }

        if (transaction == null && result.getMerchantOrderId() != null && !result.getMerchantOrderId().trim().isEmpty()) {
            transaction = transactionRepository.findByMerchantOrderId(result.getMerchantOrderId()).orElse(null);
        }

        if (transaction == null) {
            log.error("Transaction not found for gatewayRefId={} and merchantOrderId={}",
                    result.getGatewayReferenceId(), result.getMerchantOrderId());
            throw new TransactionNotFoundException("No transaction found matching webhook payload");
        }

        // Transition status
        transitionTransaction(transaction, result.getTargetStatus(), result.getReason());

        // Persist processed event
        ProcessedWebhookEvent event = new ProcessedWebhookEvent();
        event.setEventId(result.getEventId());
        event.setProvider(result.getProvider());
        event.setEventType(result.getEventType());
        event.setPayload(queueRecord.getPayload());
        event.setTransaction(transaction);
        event.setProcessedAt(Instant.now());
        processedWebhookEventRepository.save(event);

        // Update queueRecord to COMPLETED
        queueRecord.setStatus("COMPLETED");
        queueRecord.setLastError(null);
        webhookQueueRepository.save(queueRecord);

        // Audit Log
        auditService.log("TRANSACTION", transaction.getId().toString(), "WEBHOOK_STATUS_UPDATE_" + result.getTargetStatus());
        log.info("Successfully processed queued event id={} provider={}, EventId={}, TransactionId={}, NewStatus={}",
                queueRecord.getId(), result.getProvider(), result.getEventId(), transaction.getId(), transaction.getStatus());
    }

    private void transitionTransaction(Transaction transaction, TransactionStatus targetStatus, String reason) {
        TransactionStatus currentStatus = transaction.getStatus();
        if (currentStatus == targetStatus) {
            log.info("Transaction id={} is already in target status={}", transaction.getId(), targetStatus);
            return;
        }

        List<TransactionStatus> path = getTransitionPath(currentStatus, targetStatus);
        if (path.isEmpty()) {
            log.warn("No valid transition path found from current status={} to target status={} for transaction id={}",
                    currentStatus, targetStatus, transaction.getId());
            return;
        }

        log.info("Transitioning transaction id={} from current status={} to target status={} via path={}",
                transaction.getId(), currentStatus, targetStatus, path);

        for (TransactionStatus nextState : path) {
            transactionStateMachineService.transition(transaction, nextState, reason);
        }
    }

    private List<TransactionStatus> getTransitionPath(TransactionStatus current, TransactionStatus target) {
        List<TransactionStatus> path = new ArrayList<>();
        if (current == target) {
            return path;
        }

        if (target == TransactionStatus.SETTLED) {
            if (current == TransactionStatus.CREATED) {
                path.add(TransactionStatus.PROCESSING);
                path.add(TransactionStatus.AUTHORIZED);
                path.add(TransactionStatus.CAPTURED);
                path.add(TransactionStatus.SETTLED);
            } else if (current == TransactionStatus.PROCESSING) {
                path.add(TransactionStatus.AUTHORIZED);
                path.add(TransactionStatus.CAPTURED);
                path.add(TransactionStatus.SETTLED);
            } else if (current == TransactionStatus.AUTHORIZED) {
                path.add(TransactionStatus.CAPTURED);
                path.add(TransactionStatus.SETTLED);
            } else if (current == TransactionStatus.CAPTURED) {
                path.add(TransactionStatus.SETTLED);
            }
        } else if (target == TransactionStatus.FAILED) {
            if (current == TransactionStatus.CREATED || current == TransactionStatus.PROCESSING
                    || current == TransactionStatus.AUTHORIZED || current == TransactionStatus.CAPTURED) {
                path.add(TransactionStatus.FAILED);
            }
        } else if (target == TransactionStatus.REFUNDED) {
            if (current == TransactionStatus.AUTHORIZED || current == TransactionStatus.CAPTURED
                    || current == TransactionStatus.SETTLED) {
                path.add(TransactionStatus.REFUNDED);
            }
        }
        return path;
    }
}
