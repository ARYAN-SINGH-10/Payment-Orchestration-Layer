package com.paymentorchestrator.admin;

import com.paymentorchestrator.admin.DashboardSnapshot.CircuitBreakerSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.GatewayHealthSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.ReconciliationSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.TransactionStats;
import com.paymentorchestrator.admin.DashboardSnapshot.WebhookQueueSummary;
import com.paymentorchestrator.circuitbreaker.CircuitBreakerManager;
import com.paymentorchestrator.circuitbreaker.CircuitBreakerState;
import com.paymentorchestrator.circuitbreaker.GatewayCircuitBreaker;
import com.paymentorchestrator.entity.DeadLetterQueue;
import com.paymentorchestrator.entity.ReconciliationStatus;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.repository.GatewayHealthMetricRepository;
import com.paymentorchestrator.repository.ReconciliationLogRepository;
import com.paymentorchestrator.repository.TransactionRepository;
import com.paymentorchestrator.repository.WebhookQueueRepository;
import com.paymentorchestrator.webhook.DeadLetterQueueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock private TransactionRepository transactionRepository;
    @Mock private WebhookQueueRepository webhookQueueRepository;
    @Mock private ReconciliationLogRepository reconciliationLogRepository;
    @Mock private GatewayHealthMetricRepository gatewayHealthMetricRepository;
    @Mock private CircuitBreakerManager circuitBreakerManager;
    @Mock private DeadLetterQueueService deadLetterQueueService;

    private DashboardServiceImpl dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardServiceImpl(
                transactionRepository,
                webhookQueueRepository,
                reconciliationLogRepository,
                gatewayHealthMetricRepository,
                circuitBreakerManager,
                deadLetterQueueService
        );
    }

    // -----------------------------------------------------------------------
    // TransactionStats
    // -----------------------------------------------------------------------

    @Test
    void getTransactionStats_countsAllStatuses() {
        Transaction settled = buildTransaction(TransactionStatus.SETTLED);
        Transaction failed  = buildTransaction(TransactionStatus.FAILED);
        Transaction created = buildTransaction(TransactionStatus.CREATED);

        when(transactionRepository.findAll()).thenReturn(List.of(settled, failed, created));

        TransactionStats stats = dashboardService.getTransactionStats();

        assertEquals(3, stats.getTotal());
        assertEquals(1L, stats.getByStatus().get("SETTLED"));
        assertEquals(1L, stats.getByStatus().get("FAILED"));
        assertEquals(1L, stats.getByStatus().get("CREATED"));
        assertEquals(0L, stats.getByStatus().get("AUTHORIZED")); // zero-filled
    }

    @Test
    void getTransactionStats_emptyRepository_returnsZeroes() {
        when(transactionRepository.findAll()).thenReturn(List.of());

        TransactionStats stats = dashboardService.getTransactionStats();

        assertEquals(0, stats.getTotal());
        stats.getByStatus().values().forEach(v -> assertEquals(0L, v));
    }

    // -----------------------------------------------------------------------
    // WebhookQueueSummary
    // -----------------------------------------------------------------------

    @Test
    void getWebhookQueueSummary_countsCorrectly() {
        WebhookQueue pending   = buildQueue("PENDING");
        WebhookQueue retrying  = buildQueue("RETRYING");
        WebhookQueue completed = buildQueue("COMPLETED");
        WebhookQueue dlq       = buildQueue("FAILED_DLQ");

        when(webhookQueueRepository.findAll()).thenReturn(List.of(pending, retrying, completed, dlq));
        when(deadLetterQueueService.getAllDlqEvents()).thenReturn(List.of(new DeadLetterQueue()));

        WebhookQueueSummary summary = dashboardService.getWebhookQueueSummary();

        assertEquals(1L, summary.getPending());
        assertEquals(1L, summary.getRetrying());
        assertEquals(1L, summary.getCompleted());
        assertEquals(1L, summary.getFailedDlq());
        assertEquals(1L, summary.getDlqTotal());
    }

    // -----------------------------------------------------------------------
    // ReconciliationSummary
    // -----------------------------------------------------------------------

    @Test
    void getReconciliationSummary_aggregatesCorrectly() {
        when(reconciliationLogRepository.countByStatus(ReconciliationStatus.MATCHED)).thenReturn(10L);
        when(reconciliationLogRepository.countByStatus(ReconciliationStatus.MISMATCHED)).thenReturn(2L);
        when(reconciliationLogRepository.countByStatus(ReconciliationStatus.PENDING)).thenReturn(3L);

        com.paymentorchestrator.entity.ReconciliationLog log1 = new com.paymentorchestrator.entity.ReconciliationLog();
        log1.setDiscrepancyAmount(new BigDecimal("50.00"));
        com.paymentorchestrator.entity.ReconciliationLog log2 = new com.paymentorchestrator.entity.ReconciliationLog();
        log2.setDiscrepancyAmount(new BigDecimal("25.00"));

        when(reconciliationLogRepository.findByStatus(ReconciliationStatus.MISMATCHED))
                .thenReturn(List.of(log1, log2));

        ReconciliationSummary summary = dashboardService.getReconciliationSummary();

        assertEquals(10L, summary.getMatched());
        assertEquals(2L, summary.getMismatched());
        assertEquals(3L, summary.getPending());
        assertEquals(new BigDecimal("75.00"), summary.getTotalDiscrepancyAmount());
    }

    // -----------------------------------------------------------------------
    // CircuitBreakerSummaries
    // -----------------------------------------------------------------------

    @Test
    void getCircuitBreakerSummaries_returnsAllBreakers() {
        GatewayCircuitBreaker mockBreaker = mock(GatewayCircuitBreaker.class);
        when(mockBreaker.getGatewayName()).thenReturn("razorpay");
        when(mockBreaker.getPaymentMethod()).thenReturn("UPI");
        when(mockBreaker.getState()).thenReturn(CircuitBreakerState.CLOSED);
        when(mockBreaker.isAvailableForRouting()).thenReturn(true);

        when(circuitBreakerManager.getAllBreakers())
                .thenReturn(Map.of("razorpay::UPI", mockBreaker));

        List<CircuitBreakerSummary> summaries = dashboardService.getCircuitBreakerSummaries();

        assertEquals(1, summaries.size());
        assertEquals("razorpay", summaries.get(0).getGatewayName());
        assertEquals("CLOSED", summaries.get(0).getState());
        assertEquals(true, summaries.get(0).isCallPermitted());
    }

    // -----------------------------------------------------------------------
    // Full snapshot
    // -----------------------------------------------------------------------

    @Test
    void getSnapshot_capturedAtIsSet() {
        when(transactionRepository.findAll()).thenReturn(List.of());
        when(webhookQueueRepository.findAll()).thenReturn(List.of());
        when(deadLetterQueueService.getAllDlqEvents()).thenReturn(List.of());
        when(reconciliationLogRepository.countByStatus(any())).thenReturn(0L);
        when(reconciliationLogRepository.findByStatus(ReconciliationStatus.MISMATCHED)).thenReturn(List.of());
        when(gatewayHealthMetricRepository.findAll()).thenReturn(List.of());
        when(circuitBreakerManager.getAllBreakers()).thenReturn(Map.of());

        Instant before = Instant.now().minusMillis(100);
        DashboardSnapshot snapshot = dashboardService.getSnapshot();
        Instant after = Instant.now().plusMillis(100);

        assertNotNull(snapshot);
        assertNotNull(snapshot.getCapturedAt());
        // capturedAt should be between before and after
        assertEquals(true, snapshot.getCapturedAt().isAfter(before));
        assertEquals(true, snapshot.getCapturedAt().isBefore(after));
        assertNotNull(snapshot.getTransactionStats());
        assertNotNull(snapshot.getWebhookQueueSummary());
        assertNotNull(snapshot.getReconciliationSummary());
        assertNotNull(snapshot.getGatewayHealthSummaries());
        assertNotNull(snapshot.getCircuitBreakerSummaries());
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Transaction buildTransaction(TransactionStatus status) {
        Transaction t = new Transaction();
        t.setStatus(status);
        return t;
    }

    private WebhookQueue buildQueue(String status) {
        WebhookQueue q = new WebhookQueue();
        q.setStatus(status);
        return q;
    }
}
