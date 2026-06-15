package com.paymentorchestrator.reconciliation;

import com.paymentorchestrator.entity.ReconciliationLog;
import com.paymentorchestrator.entity.ReconciliationStatus;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.exception.TransactionNotFoundException;
import com.paymentorchestrator.gateway.GatewayOrchestrationService;
import com.paymentorchestrator.gateway.dto.GatewayResultStatus;
import com.paymentorchestrator.gateway.dto.GatewayStatusResponse;
import com.paymentorchestrator.repository.ReconciliationLogRepository;
import com.paymentorchestrator.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReconciliationServiceImplTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private ReconciliationLogRepository reconciliationLogRepository;

    @Mock
    private GatewayOrchestrationService gatewayOrchestrationService;

    private ReconciliationServiceImpl reconciliationService;

    private Transaction settledTransaction;

    @BeforeEach
    void setUp() {
        reconciliationService = new ReconciliationServiceImpl(
                transactionRepository,
                reconciliationLogRepository,
                gatewayOrchestrationService
        );

        settledTransaction = Transaction.builder()
                .merchantOrderId("ORDER-001")
                .amount(new BigDecimal("500.00"))
                .currency("INR")
                .paymentMethod("UPI")
                .traceId("trace-abc-123")
                .gateway("razorpay")
                .gatewayReferenceId("pay_test123")
                .build();
        settledTransaction.setStatus(TransactionStatus.SETTLED);
    }

    // -----------------------------------------------------------------------
    // reconcile(gatewayReferenceId)
    // -----------------------------------------------------------------------

    @Test
    void reconcile_byGatewayRef_matched_savesMatchedLog() {
        GatewayStatusResponse gwResponse = GatewayStatusResponse.builder()
                .status(GatewayResultStatus.SUCCESS)
                .paymentStatus("SETTLED")
                .amount(new BigDecimal("500.00"))
                .build();

        when(transactionRepository.findByGatewayReferenceId("pay_test123"))
                .thenReturn(Optional.of(settledTransaction));
        when(gatewayOrchestrationService.getPaymentStatus(settledTransaction)).thenReturn(gwResponse);
        when(reconciliationLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReconciliationLog result = reconciliationService.reconcile("pay_test123");

        assertEquals(ReconciliationStatus.MATCHED, result.getStatus());
        assertEquals(BigDecimal.ZERO, result.getDiscrepancyAmount());
        assertNotNull(result.getReconciledAt());
        verify(reconciliationLogRepository).save(any(ReconciliationLog.class));
    }

    @Test
    void reconcile_byGatewayRef_notFound_throwsException() {
        when(transactionRepository.findByGatewayReferenceId("pay_unknown"))
                .thenReturn(Optional.empty());

        assertThrows(TransactionNotFoundException.class,
                () -> reconciliationService.reconcile("pay_unknown"));

        verify(reconciliationLogRepository, never()).save(any());
    }

    // -----------------------------------------------------------------------
    // reconcileById
    // -----------------------------------------------------------------------

    @Test
    void reconcileById_statusMismatch_savesMismatchedLog() {
        // Internal = SETTLED, Gateway = FAILED → MISMATCHED
        GatewayStatusResponse gwResponse = GatewayStatusResponse.builder()
                .status(GatewayResultStatus.FAILED)
                .paymentStatus("FAILED")
                .amount(new BigDecimal("500.00"))
                .build();

        when(transactionRepository.findById(1L)).thenReturn(Optional.of(settledTransaction));
        when(gatewayOrchestrationService.getPaymentStatus(settledTransaction)).thenReturn(gwResponse);
        when(reconciliationLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReconciliationLog result = reconciliationService.reconcileById(1L);

        assertEquals(ReconciliationStatus.MISMATCHED, result.getStatus());
        assertNotNull(result.getNotes());
        assertTrue(result.getNotes().contains("SETTLED"));
        assertTrue(result.getNotes().contains("FAILED"));
    }

    @Test
    void reconcileById_amountDiscrepancy_savesMismatchedLog() {
        // Gateway returns different amount → MISMATCHED
        GatewayStatusResponse gwResponse = GatewayStatusResponse.builder()
                .status(GatewayResultStatus.SUCCESS)
                .paymentStatus("SETTLED")
                .amount(new BigDecimal("450.00"))   // 50 less than internal 500
                .build();

        when(transactionRepository.findById(2L)).thenReturn(Optional.of(settledTransaction));
        when(gatewayOrchestrationService.getPaymentStatus(settledTransaction)).thenReturn(gwResponse);
        when(reconciliationLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReconciliationLog result = reconciliationService.reconcileById(2L);

        assertEquals(ReconciliationStatus.MISMATCHED, result.getStatus());
        assertEquals(new BigDecimal("50.00"), result.getDiscrepancyAmount());
    }

    @Test
    void reconcileById_noGatewayReference_savesPendingLog() {
        Transaction noRefTransaction = Transaction.builder()
                .merchantOrderId("ORDER-NEW")
                .amount(new BigDecimal("100.00"))
                .currency("INR")
                .paymentMethod("CARD")
                .traceId("trace-new")
                .build();
        noRefTransaction.setStatus(TransactionStatus.CREATED);

        when(transactionRepository.findById(3L)).thenReturn(Optional.of(noRefTransaction));
        when(reconciliationLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReconciliationLog result = reconciliationService.reconcileById(3L);

        assertEquals(ReconciliationStatus.PENDING, result.getStatus());
        verify(gatewayOrchestrationService, never()).getPaymentStatus(any());
    }

    @Test
    void reconcileById_gatewayFetchFails_savesPendingLog() {
        when(transactionRepository.findById(4L)).thenReturn(Optional.of(settledTransaction));
        when(gatewayOrchestrationService.getPaymentStatus(settledTransaction))
                .thenThrow(new RuntimeException("Gateway timeout"));
        when(reconciliationLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReconciliationLog result = reconciliationService.reconcileById(4L);

        assertEquals(ReconciliationStatus.PENDING, result.getStatus());
        assertTrue(result.getNotes().contains("Gateway status fetch failed"));
    }

    // -----------------------------------------------------------------------
    // reconcileAll
    // -----------------------------------------------------------------------

    @Test
    void reconcileAll_processesEligibleTransactions() {
        settledTransaction.setCreatedAt(Instant.now().minusSeconds(3600)); // 1 hour ago

        Transaction noRefTx = Transaction.builder()
                .merchantOrderId("ORDER-002")
                .amount(BigDecimal.TEN)
                .currency("INR")
                .paymentMethod("CARD")
                .traceId("trace-no-ref")
                .build();
        noRefTx.setStatus(TransactionStatus.AUTHORIZED);
        // No gatewayReferenceId — should be skipped

        when(transactionRepository.findAll()).thenReturn(List.of(settledTransaction, noRefTx));
        GatewayStatusResponse gwResponse = GatewayStatusResponse.builder()
                .status(GatewayResultStatus.SUCCESS)
                .paymentStatus("SETTLED")
                .amount(new BigDecimal("500.00"))
                .build();
        when(gatewayOrchestrationService.getPaymentStatus(settledTransaction)).thenReturn(gwResponse);
        when(reconciliationLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        int count = reconciliationService.reconcileAll(24);

        // Only settledTransaction is eligible (has gatewayReferenceId)
        assertEquals(1, count);
        verify(reconciliationLogRepository, times(1)).save(any());
    }

    // -----------------------------------------------------------------------
    // getDiscrepancies / getReconciliationLogs
    // -----------------------------------------------------------------------

    @Test
    void getDiscrepancies_returnsMismatchedLogs() {
        ReconciliationLog mismatch = new ReconciliationLog();
        mismatch.setStatus(ReconciliationStatus.MISMATCHED);

        when(reconciliationLogRepository.findByStatus(ReconciliationStatus.MISMATCHED))
                .thenReturn(List.of(mismatch));

        List<ReconciliationLog> result = reconciliationService.getDiscrepancies();

        assertEquals(1, result.size());
        assertEquals(ReconciliationStatus.MISMATCHED, result.get(0).getStatus());
    }

    @Test
    void getReconciliationLogs_returnsAllLogsForTransaction() {
        ReconciliationLog log1 = new ReconciliationLog();
        log1.setStatus(ReconciliationStatus.MATCHED);
        ReconciliationLog log2 = new ReconciliationLog();
        log2.setStatus(ReconciliationStatus.MISMATCHED);

        when(reconciliationLogRepository.findByTransactionId(10L))
                .thenReturn(List.of(log1, log2));

        List<ReconciliationLog> result = reconciliationService.getReconciliationLogs(10L);

        assertEquals(2, result.size());
    }
}
