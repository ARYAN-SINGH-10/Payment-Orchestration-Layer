package com.paymentorchestrator.admin;

import com.paymentorchestrator.admin.DashboardSnapshot.CircuitBreakerSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.GatewayHealthSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.ReconciliationSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.TransactionStats;
import com.paymentorchestrator.admin.DashboardSnapshot.WebhookQueueSummary;
import com.paymentorchestrator.circuitbreaker.CircuitBreakerManager;
import com.paymentorchestrator.circuitbreaker.GatewayCircuitBreaker;
import com.paymentorchestrator.entity.GatewayHealthMetric;
import com.paymentorchestrator.entity.ReconciliationLog;
import com.paymentorchestrator.entity.ReconciliationStatus;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.repository.GatewayHealthMetricRepository;
import com.paymentorchestrator.repository.ReconciliationLogRepository;
import com.paymentorchestrator.repository.TransactionRepository;
import com.paymentorchestrator.repository.WebhookQueueRepository;
import com.paymentorchestrator.webhook.DeadLetterQueueService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardServiceImpl implements DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardServiceImpl.class);

    private final TransactionRepository transactionRepository;
    private final WebhookQueueRepository webhookQueueRepository;
    private final ReconciliationLogRepository reconciliationLogRepository;
    private final GatewayHealthMetricRepository gatewayHealthMetricRepository;
    private final CircuitBreakerManager circuitBreakerManager;
    private final DeadLetterQueueService deadLetterQueueService;

    public DashboardServiceImpl(
            TransactionRepository transactionRepository,
            WebhookQueueRepository webhookQueueRepository,
            ReconciliationLogRepository reconciliationLogRepository,
            GatewayHealthMetricRepository gatewayHealthMetricRepository,
            CircuitBreakerManager circuitBreakerManager,
            DeadLetterQueueService deadLetterQueueService) {
        this.transactionRepository = transactionRepository;
        this.webhookQueueRepository = webhookQueueRepository;
        this.reconciliationLogRepository = reconciliationLogRepository;
        this.gatewayHealthMetricRepository = gatewayHealthMetricRepository;
        this.circuitBreakerManager = circuitBreakerManager;
        this.deadLetterQueueService = deadLetterQueueService;
    }

    // -----------------------------------------------------------------------
    // Full snapshot
    // -----------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public DashboardSnapshot getSnapshot() {
        log.info("[Dashboard] Building full system snapshot");
        return new DashboardSnapshot(
                Instant.now(),
                getTransactionStats(),
                getWebhookQueueSummary(),
                getReconciliationSummary(),
                getGatewayHealthSummaries(),
                getCircuitBreakerSummaries()
        );
    }

    // -----------------------------------------------------------------------
    // Transaction Stats
    // -----------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public TransactionStats getTransactionStats() {
        List<Transaction> all = transactionRepository.findAll();
        Map<String, Long> byStatus = new LinkedHashMap<>();

        for (TransactionStatus status : TransactionStatus.values()) {
            byStatus.put(status.name(), 0L);
        }

        for (Transaction t : all) {
            if (t.getStatus() != null) {
                byStatus.merge(t.getStatus().name(), 1L, Long::sum);
            }
        }

        return new TransactionStats(all.size(), byStatus);
    }

    // -----------------------------------------------------------------------
    // Gateway Health
    // -----------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<GatewayHealthSummary> getGatewayHealthSummaries() {
        List<GatewayHealthMetric> all = gatewayHealthMetricRepository.findAll();

        // Latest metric per (gatewayRouteId + paymentMethod) — findAll is already used
        // so group by route name + method and keep most recent
        Map<String, GatewayHealthMetric> latestByKey = new LinkedHashMap<>();
        for (GatewayHealthMetric m : all) {
            String key = m.getGatewayRoute().getGatewayName() + "::" + m.getPaymentMethod();
            GatewayHealthMetric existing = latestByKey.get(key);
            if (existing == null || m.getRecordedAt().isAfter(existing.getRecordedAt())) {
                latestByKey.put(key, m);
            }
        }

        List<GatewayHealthSummary> summaries = new ArrayList<>();
        for (GatewayHealthMetric m : latestByKey.values()) {
            summaries.add(new GatewayHealthSummary(
                    m.getGatewayRoute().getGatewayName(),
                    m.getPaymentMethod(),
                    m.getStatus() != null ? m.getStatus().name() : "UNKNOWN",
                    m.getCircuitBreakerState() != null ? m.getCircuitBreakerState().name() : "UNKNOWN",
                    m.getSuccessRate(),
                    m.getLatencyMs() != null ? m.getLatencyMs() : 0L,
                    m.getSuccessCount() != null ? m.getSuccessCount() : 0,
                    m.getFailureCount() != null ? m.getFailureCount() : 0,
                    m.getRecordedAt()
            ));
        }

        return summaries;
    }

    // -----------------------------------------------------------------------
    // Circuit Breakers
    // -----------------------------------------------------------------------

    @Override
    public List<CircuitBreakerSummary> getCircuitBreakerSummaries() {
        Map<String, GatewayCircuitBreaker> breakers = circuitBreakerManager.getAllBreakers();
        List<CircuitBreakerSummary> summaries = new ArrayList<>();

        for (GatewayCircuitBreaker breaker : breakers.values()) {
            summaries.add(new CircuitBreakerSummary(
                    breaker.getGatewayName(),
                    breaker.getPaymentMethod(),
                    breaker.getState().name(),
                    breaker.isAvailableForRouting()
            ));
        }

        return summaries;
    }

    // -----------------------------------------------------------------------
    // Webhook Queue
    // -----------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public WebhookQueueSummary getWebhookQueueSummary() {
        List<WebhookQueue> all = webhookQueueRepository.findAll();

        long pending   = all.stream().filter(e -> "PENDING".equals(e.getStatus())).count();
        long retrying  = all.stream().filter(e -> "RETRYING".equals(e.getStatus())).count();
        long completed = all.stream().filter(e -> "COMPLETED".equals(e.getStatus())).count();
        long failedDlq = all.stream().filter(e -> "FAILED_DLQ".equals(e.getStatus())).count();
        long dlqTotal  = deadLetterQueueService.getAllDlqEvents().size();

        return new WebhookQueueSummary(pending, retrying, completed, failedDlq, dlqTotal);
    }

    // -----------------------------------------------------------------------
    // Reconciliation
    // -----------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public ReconciliationSummary getReconciliationSummary() {
        long matched    = reconciliationLogRepository.countByStatus(ReconciliationStatus.MATCHED);
        long mismatched = reconciliationLogRepository.countByStatus(ReconciliationStatus.MISMATCHED);
        long pending    = reconciliationLogRepository.countByStatus(ReconciliationStatus.PENDING);

        List<ReconciliationLog> discrepancies =
                reconciliationLogRepository.findByStatus(ReconciliationStatus.MISMATCHED);

        BigDecimal totalDiscrepancy = discrepancies.stream()
                .map(l -> l.getDiscrepancyAmount() != null ? l.getDiscrepancyAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new ReconciliationSummary(matched, mismatched, pending, totalDiscrepancy);
    }
}
