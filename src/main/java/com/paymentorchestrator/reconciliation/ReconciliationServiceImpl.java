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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

@Service
public class ReconciliationServiceImpl implements ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationServiceImpl.class);

    /** Internal statuses that represent a completed/settled payment we want to cross-check. */
    private static final Set<TransactionStatus> RECONCILABLE_STATUSES = Set.of(
            TransactionStatus.AUTHORIZED,
            TransactionStatus.CAPTURED,
            TransactionStatus.SETTLED
    );

    private final TransactionRepository transactionRepository;
    private final ReconciliationLogRepository reconciliationLogRepository;
    private final GatewayOrchestrationService gatewayOrchestrationService;

    public ReconciliationServiceImpl(
            TransactionRepository transactionRepository,
            ReconciliationLogRepository reconciliationLogRepository,
            GatewayOrchestrationService gatewayOrchestrationService) {
        this.transactionRepository = transactionRepository;
        this.reconciliationLogRepository = reconciliationLogRepository;
        this.gatewayOrchestrationService = gatewayOrchestrationService;
    }

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    @Override
    @Transactional
    public ReconciliationLog reconcile(String gatewayReferenceId) {
        Transaction transaction = transactionRepository.findByGatewayReferenceId(gatewayReferenceId)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "No transaction found for gatewayReferenceId: " + gatewayReferenceId));
        return reconcileTransaction(transaction);
    }

    @Override
    @Transactional
    public ReconciliationLog reconcileById(Long transactionId) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found with id: " + transactionId));
        return reconcileTransaction(transaction);
    }

    @Override
    @Transactional
    public int reconcileAll(int hoursBack) {
        Instant since = Instant.now().minus(hoursBack, ChronoUnit.HOURS);
        List<Transaction> transactions = transactionRepository.findAll().stream()
                .filter(t -> t.getCreatedAt() != null && t.getCreatedAt().isAfter(since))
                .filter(t -> t.getGatewayReferenceId() != null)
                .filter(t -> RECONCILABLE_STATUSES.contains(t.getStatus()))
                .toList();

        log.info("[reconcileAll] Reconciling {} transactions created within last {} hours",
                transactions.size(), hoursBack);

        int count = 0;
        for (Transaction transaction : transactions) {
            try {
                reconcileTransaction(transaction);
                count++;
            } catch (Exception e) {
                log.warn("[reconcileAll] Failed to reconcile transactionId={}: {}",
                        transaction.getId(), e.getMessage());
            }
        }

        log.info("[reconcileAll] Completed reconciliation for {}/{} transactions", count, transactions.size());
        return count;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationLog> getReconciliationLogs(Long transactionId) {
        return reconciliationLogRepository.findByTransactionId(transactionId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationLog> getDiscrepancies() {
        return reconciliationLogRepository.findByStatus(ReconciliationStatus.MISMATCHED);
    }

    // -----------------------------------------------------------------------
    // Core reconciliation logic
    // -----------------------------------------------------------------------

    private ReconciliationLog reconcileTransaction(Transaction transaction) {
        log.info("[reconcile] Starting reconciliation for transactionId={} traceId={}",
                transaction.getId(), transaction.getTraceId());

        // If we have no gateway info yet, record as PENDING
        if (transaction.getGateway() == null || transaction.getGatewayReferenceId() == null) {
            log.warn("[reconcile] Transaction id={} has no gateway reference — recording PENDING",
                    transaction.getId());
            return persistLog(transaction, ReconciliationStatus.PENDING,
                    null, null, BigDecimal.ZERO, "No gateway reference available");
        }

        GatewayStatusResponse gatewayResponse;
        try {
            gatewayResponse = gatewayOrchestrationService.getPaymentStatus(transaction);
        } catch (Exception e) {
            log.error("[reconcile] Failed to fetch gateway status for transactionId={}: {}",
                    transaction.getId(), e.getMessage());
            return persistLog(transaction, ReconciliationStatus.PENDING,
                    null, e.getMessage(), BigDecimal.ZERO, "Gateway status fetch failed");
        }

        String gatewayStatusStr = gatewayResponse.getPaymentStatus() != null
                ? gatewayResponse.getPaymentStatus()
                : (gatewayResponse.getStatus() != null ? gatewayResponse.getStatus().name() : "UNKNOWN");

        TransactionStatus internalStatus = transaction.getStatus();
        boolean isMatch = isStatusMatch(internalStatus, gatewayResponse);

        BigDecimal discrepancy = calculateDiscrepancy(transaction.getAmount(), gatewayResponse.getAmount());
        boolean amountMatch = discrepancy.compareTo(BigDecimal.ZERO) == 0;

        if (isMatch && amountMatch) {
            log.info("[reconcile] MATCHED for transactionId={} internalStatus={} gatewayStatus={}",
                    transaction.getId(), internalStatus, gatewayStatusStr);
            return persistLog(transaction, ReconciliationStatus.MATCHED,
                    gatewayStatusStr, null, BigDecimal.ZERO, "Status and amount match");
        } else {
            String notes = buildMismatchNotes(internalStatus, gatewayStatusStr, discrepancy, amountMatch);
            log.warn("[reconcile] MISMATCHED for transactionId={} — {}",
                    transaction.getId(), notes);
            return persistLog(transaction, ReconciliationStatus.MISMATCHED,
                    gatewayStatusStr, null, discrepancy, notes);
        }
    }

    /**
     * Maps internal {@link TransactionStatus} to what the gateway should report.
     * We treat SUCCESS / AUTHORIZED / CAPTURED / SETTLED as semantically equivalent on the gateway side.
     */
    private boolean isStatusMatch(TransactionStatus internal, GatewayStatusResponse gatewayResponse) {
        if (gatewayResponse.getStatus() == null) {
            return false;
        }
        GatewayResultStatus gwStatus = gatewayResponse.getStatus();

        return switch (internal) {
            case AUTHORIZED, CAPTURED, SETTLED -> gwStatus == GatewayResultStatus.SUCCESS;
            case FAILED -> gwStatus == GatewayResultStatus.FAILED;
            case REFUNDED -> "REFUNDED".equalsIgnoreCase(gatewayResponse.getPaymentStatus());
            case PROCESSING -> gwStatus == GatewayResultStatus.PENDING;
            case CREATED -> gwStatus == GatewayResultStatus.PENDING;
        };
    }

    private BigDecimal calculateDiscrepancy(BigDecimal internal, BigDecimal gateway) {
        if (gateway == null) {
            return BigDecimal.ZERO; // gateway doesn't return amount — skip amount check
        }
        return internal.subtract(gateway).abs();
    }

    private String buildMismatchNotes(
            TransactionStatus internal, String gatewayStatus,
            BigDecimal discrepancy, boolean amountMatch) {
        StringBuilder sb = new StringBuilder();
        sb.append("Internal status: ").append(internal)
          .append(", Gateway status: ").append(gatewayStatus);
        if (!amountMatch) {
            sb.append(", Amount discrepancy: ").append(discrepancy);
        }
        return sb.toString();
    }

    private ReconciliationLog persistLog(
            Transaction transaction,
            ReconciliationStatus status,
            String gatewayStatus,
            String errorMessage,
            BigDecimal discrepancyAmount,
            String notes) {

        ReconciliationLog rlog = new ReconciliationLog();
        rlog.setTransaction(transaction);
        rlog.setStatus(status);
        rlog.setGatewayStatus(gatewayStatus);
        rlog.setDiscrepancyAmount(discrepancyAmount);
        rlog.setNotes(errorMessage != null ? notes + " | Error: " + errorMessage : notes);
        rlog.setReconciledAt(Instant.now());

        return reconciliationLogRepository.save(rlog);
    }
}
