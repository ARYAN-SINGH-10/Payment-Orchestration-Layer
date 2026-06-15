package com.paymentorchestrator.reconciliation;

import com.paymentorchestrator.entity.ReconciliationLog;

import java.util.List;

public interface ReconciliationService {

    /** Reconcile a transaction by its gateway reference ID (e.g. pay_xxx, pi_xxx). */
    ReconciliationLog reconcile(String gatewayReferenceId);

    /** Reconcile a transaction by its internal DB id. */
    ReconciliationLog reconcileById(Long transactionId);

    /**
     * Batch-reconcile all transactions created within the last {@code hoursBack} hours
     * that are not already in a terminal FAILED or REFUNDED state.
     *
     * @return number of transactions reconciled
     */
    int reconcileAll(int hoursBack);

    /** Return all reconciliation logs for a transaction. */
    List<ReconciliationLog> getReconciliationLogs(Long transactionId);

    /** Return all logs with status MISMATCHED. */
    List<ReconciliationLog> getDiscrepancies();
}
