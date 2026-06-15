package com.paymentorchestrator.reconciliation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled job that automatically triggers reconciliation for all transactions
 * created in the last 24 hours every 30 minutes.
 *
 * <p>Runs only if there are transactions with a gateway reference and a
 * reconcilable status (AUTHORIZED, CAPTURED, SETTLED).</p>
 */
@Component
public class ReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationScheduler.class);

    private static final int DEFAULT_HOURS_BACK = 24;

    private final ReconciliationService reconciliationService;

    public ReconciliationScheduler(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    /**
     * Runs every 30 minutes (1_800_000 ms).
     * Adjust via application property {@code reconciliation.scheduler.fixed-delay} if needed.
     */
    @Scheduled(fixedDelayString = "${reconciliation.scheduler.fixed-delay:1800000}")
    public void scheduledReconciliation() {
        log.info("[ReconciliationScheduler] Starting scheduled batch reconciliation (last {} hours)",
                DEFAULT_HOURS_BACK);
        try {
            int count = reconciliationService.reconcileAll(DEFAULT_HOURS_BACK);
            log.info("[ReconciliationScheduler] Scheduled reconciliation complete — {} transactions processed",
                    count);
        } catch (Exception e) {
            log.error("[ReconciliationScheduler] Scheduled reconciliation failed: {}", e.getMessage(), e);
        }
    }
}
