package com.paymentorchestrator.admin;

import com.paymentorchestrator.admin.DashboardSnapshot.CircuitBreakerSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.GatewayHealthSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.ReconciliationSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.TransactionStats;
import com.paymentorchestrator.admin.DashboardSnapshot.WebhookQueueSummary;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin Dashboard API — provides a unified operational view of the
 * payment orchestration system for monitoring and operations teams.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * Full system snapshot — all metrics in one call.
     * GET /api/v1/admin/dashboard
     */
    @GetMapping("/dashboard")
    public ResponseEntity<DashboardSnapshot> getDashboard() {
        return ResponseEntity.ok(dashboardService.getSnapshot());
    }

    /**
     * Transaction counts by status.
     * GET /api/v1/admin/transactions/stats
     */
    @GetMapping("/transactions/stats")
    public ResponseEntity<TransactionStats> getTransactionStats() {
        return ResponseEntity.ok(dashboardService.getTransactionStats());
    }

    /**
     * Latest gateway health metrics per gateway+paymentMethod.
     * GET /api/v1/admin/gateways/health
     */
    @GetMapping("/gateways/health")
    public ResponseEntity<List<GatewayHealthSummary>> getGatewayHealth() {
        return ResponseEntity.ok(dashboardService.getGatewayHealthSummaries());
    }

    /**
     * Current circuit breaker states for all known gateway pairs.
     * GET /api/v1/admin/gateways/circuit-breakers
     */
    @GetMapping("/gateways/circuit-breakers")
    public ResponseEntity<List<CircuitBreakerSummary>> getCircuitBreakers() {
        return ResponseEntity.ok(dashboardService.getCircuitBreakerSummaries());
    }

    /**
     * Webhook queue depth and DLQ size.
     * GET /api/v1/admin/webhooks/summary
     */
    @GetMapping("/webhooks/summary")
    public ResponseEntity<WebhookQueueSummary> getWebhookSummary() {
        return ResponseEntity.ok(dashboardService.getWebhookQueueSummary());
    }

    /**
     * Reconciliation outcome counts and total discrepancy amount.
     * GET /api/v1/admin/reconciliation/summary
     */
    @GetMapping("/reconciliation/summary")
    public ResponseEntity<ReconciliationSummary> getReconciliationSummary() {
        return ResponseEntity.ok(dashboardService.getReconciliationSummary());
    }
}
