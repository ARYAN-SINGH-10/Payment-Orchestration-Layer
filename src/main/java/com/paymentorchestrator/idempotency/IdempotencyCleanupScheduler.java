package com.paymentorchestrator.idempotency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IdempotencyCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyCleanupScheduler.class);

    private final IdempotencyService idempotencyService;

    public IdempotencyCleanupScheduler(IdempotencyService idempotencyService) {
        this.idempotencyService = idempotencyService;
    }

    @Scheduled(cron = "${idempotency.cleanup-cron:0 0 * * * *}")
    public void cleanupExpiredKeys() {
        log.info("Starting idempotency key cleanup job");
        int deleted = idempotencyService.deleteExpiredKeys();
        log.info("Completed idempotency key cleanup job, deleted={}", deleted);
    }
}
