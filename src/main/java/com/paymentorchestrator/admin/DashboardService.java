package com.paymentorchestrator.admin;

import com.paymentorchestrator.admin.DashboardSnapshot.CircuitBreakerSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.GatewayHealthSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.ReconciliationSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.TransactionStats;
import com.paymentorchestrator.admin.DashboardSnapshot.WebhookQueueSummary;

import java.util.List;

public interface DashboardService {

    /** Full system snapshot — aggregates all sub-summaries. */
    DashboardSnapshot getSnapshot();

    /** Transaction counts broken down by status. */
    TransactionStats getTransactionStats();

    /** Latest gateway health metrics per gateway+paymentMethod. */
    List<GatewayHealthSummary> getGatewayHealthSummaries();

    /** In-memory circuit breaker states for all known gateway+paymentMethod pairs. */
    List<CircuitBreakerSummary> getCircuitBreakerSummaries();

    /** Webhook queue depth and DLQ size. */
    WebhookQueueSummary getWebhookQueueSummary();

    /** Reconciliation log counts and total discrepancy amount. */
    ReconciliationSummary getReconciliationSummary();
}
