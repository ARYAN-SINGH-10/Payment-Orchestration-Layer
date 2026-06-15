package com.paymentorchestrator.admin;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Immutable snapshot of the entire payment system's operational health,
 * captured at a single point in time.
 */
public class DashboardSnapshot {

    private final Instant capturedAt;
    private final TransactionStats transactionStats;
    private final WebhookQueueSummary webhookQueueSummary;
    private final ReconciliationSummary reconciliationSummary;
    private final List<GatewayHealthSummary> gatewayHealthSummaries;
    private final List<CircuitBreakerSummary> circuitBreakerSummaries;

    public DashboardSnapshot(
            Instant capturedAt,
            TransactionStats transactionStats,
            WebhookQueueSummary webhookQueueSummary,
            ReconciliationSummary reconciliationSummary,
            List<GatewayHealthSummary> gatewayHealthSummaries,
            List<CircuitBreakerSummary> circuitBreakerSummaries) {
        this.capturedAt = capturedAt;
        this.transactionStats = transactionStats;
        this.webhookQueueSummary = webhookQueueSummary;
        this.reconciliationSummary = reconciliationSummary;
        this.gatewayHealthSummaries = gatewayHealthSummaries;
        this.circuitBreakerSummaries = circuitBreakerSummaries;
    }

    public Instant getCapturedAt() { return capturedAt; }
    public TransactionStats getTransactionStats() { return transactionStats; }
    public WebhookQueueSummary getWebhookQueueSummary() { return webhookQueueSummary; }
    public ReconciliationSummary getReconciliationSummary() { return reconciliationSummary; }
    public List<GatewayHealthSummary> getGatewayHealthSummaries() { return gatewayHealthSummaries; }
    public List<CircuitBreakerSummary> getCircuitBreakerSummaries() { return circuitBreakerSummaries; }

    // -----------------------------------------------------------------------
    // Nested DTOs
    // -----------------------------------------------------------------------

    public static class TransactionStats {
        private final long total;
        private final Map<String, Long> byStatus;

        public TransactionStats(long total, Map<String, Long> byStatus) {
            this.total = total;
            this.byStatus = byStatus;
        }

        public long getTotal() { return total; }
        public Map<String, Long> getByStatus() { return byStatus; }
    }

    public static class WebhookQueueSummary {
        private final long pending;
        private final long retrying;
        private final long completed;
        private final long failedDlq;
        private final long dlqTotal;

        public WebhookQueueSummary(long pending, long retrying, long completed,
                                   long failedDlq, long dlqTotal) {
            this.pending = pending;
            this.retrying = retrying;
            this.completed = completed;
            this.failedDlq = failedDlq;
            this.dlqTotal = dlqTotal;
        }

        public long getPending() { return pending; }
        public long getRetrying() { return retrying; }
        public long getCompleted() { return completed; }
        public long getFailedDlq() { return failedDlq; }
        public long getDlqTotal() { return dlqTotal; }
    }

    public static class ReconciliationSummary {
        private final long matched;
        private final long mismatched;
        private final long pending;
        private final BigDecimal totalDiscrepancyAmount;

        public ReconciliationSummary(long matched, long mismatched, long pending,
                                     BigDecimal totalDiscrepancyAmount) {
            this.matched = matched;
            this.mismatched = mismatched;
            this.pending = pending;
            this.totalDiscrepancyAmount = totalDiscrepancyAmount;
        }

        public long getMatched() { return matched; }
        public long getMismatched() { return mismatched; }
        public long getPending() { return pending; }
        public BigDecimal getTotalDiscrepancyAmount() { return totalDiscrepancyAmount; }
    }

    public static class GatewayHealthSummary {
        private final String gatewayName;
        private final String paymentMethod;
        private final String status;
        private final String circuitBreakerState;
        private final BigDecimal successRate;
        private final long latencyMs;
        private final int successCount;
        private final int failureCount;
        private final Instant recordedAt;

        public GatewayHealthSummary(String gatewayName, String paymentMethod, String status,
                                    String circuitBreakerState, BigDecimal successRate,
                                    long latencyMs, int successCount, int failureCount,
                                    Instant recordedAt) {
            this.gatewayName = gatewayName;
            this.paymentMethod = paymentMethod;
            this.status = status;
            this.circuitBreakerState = circuitBreakerState;
            this.successRate = successRate;
            this.latencyMs = latencyMs;
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.recordedAt = recordedAt;
        }

        public String getGatewayName() { return gatewayName; }
        public String getPaymentMethod() { return paymentMethod; }
        public String getStatus() { return status; }
        public String getCircuitBreakerState() { return circuitBreakerState; }
        public BigDecimal getSuccessRate() { return successRate; }
        public long getLatencyMs() { return latencyMs; }
        public int getSuccessCount() { return successCount; }
        public int getFailureCount() { return failureCount; }
        public Instant getRecordedAt() { return recordedAt; }
    }

    public static class CircuitBreakerSummary {
        private final String gatewayName;
        private final String paymentMethod;
        private final String state;
        private final boolean callPermitted;

        public CircuitBreakerSummary(String gatewayName, String paymentMethod,
                                     String state, boolean callPermitted) {
            this.gatewayName = gatewayName;
            this.paymentMethod = paymentMethod;
            this.state = state;
            this.callPermitted = callPermitted;
        }

        public String getGatewayName() { return gatewayName; }
        public String getPaymentMethod() { return paymentMethod; }
        public String getState() { return state; }
        public boolean isCallPermitted() { return callPermitted; }
    }
}
