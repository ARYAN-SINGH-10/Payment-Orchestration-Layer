package com.paymentorchestrator.reconciliation;

import com.paymentorchestrator.entity.ReconciliationLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/reconciliation")
public class ReconciliationController {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationController.class);

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    /**
     * Reconcile a single transaction by its internal DB id.
     * POST /api/v1/reconciliation/{id}
     */
    @PostMapping("/{id}")
    public ResponseEntity<ReconciliationLog> reconcileById(@PathVariable Long id) {
        log.info("[ReconciliationController] Reconciling transactionId={}", id);
        ReconciliationLog result = reconciliationService.reconcileById(id);
        return ResponseEntity.ok(result);
    }

    /**
     * Reconcile a single transaction by gateway reference ID (e.g. pay_xxx, pi_xxx).
     * POST /api/v1/reconciliation/reference/{refId}
     */
    @PostMapping("/reference/{refId}")
    public ResponseEntity<ReconciliationLog> reconcileByReference(@PathVariable String refId) {
        log.info("[ReconciliationController] Reconciling gatewayReferenceId={}", refId);
        ReconciliationLog result = reconciliationService.reconcile(refId);
        return ResponseEntity.ok(result);
    }

    /**
     * Batch reconcile all recent transactions.
     * POST /api/v1/reconciliation/batch?hoursBack=24
     */
    @PostMapping("/batch")
    public ResponseEntity<Map<String, Object>> reconcileBatch(
            @RequestParam(defaultValue = "24") int hoursBack) {
        log.info("[ReconciliationController] Batch reconcile triggered, hoursBack={}", hoursBack);
        int count = reconciliationService.reconcileAll(hoursBack);
        return ResponseEntity.ok(Map.of(
                "reconciled", count,
                "hoursBack", hoursBack,
                "message", "Batch reconciliation complete"
        ));
    }

    /**
     * Get all reconciliation logs for a transaction.
     * GET /api/v1/reconciliation/{id}/logs
     */
    @GetMapping("/{id}/logs")
    public ResponseEntity<List<ReconciliationLog>> getLogs(@PathVariable Long id) {
        List<ReconciliationLog> logs = reconciliationService.getReconciliationLogs(id);
        return ResponseEntity.ok(logs);
    }

    /**
     * Get all MISMATCHED reconciliation logs.
     * GET /api/v1/reconciliation/discrepancies
     */
    @GetMapping("/discrepancies")
    public ResponseEntity<List<ReconciliationLog>> getDiscrepancies() {
        List<ReconciliationLog> discrepancies = reconciliationService.getDiscrepancies();
        return ResponseEntity.ok(discrepancies);
    }
}
