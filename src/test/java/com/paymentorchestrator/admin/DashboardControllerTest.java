package com.paymentorchestrator.admin;

import com.paymentorchestrator.admin.DashboardSnapshot.CircuitBreakerSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.GatewayHealthSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.ReconciliationSummary;
import com.paymentorchestrator.admin.DashboardSnapshot.TransactionStats;
import com.paymentorchestrator.admin.DashboardSnapshot.WebhookQueueSummary;
import com.paymentorchestrator.idempotency.IdempotencyInterceptor;
import com.paymentorchestrator.idempotency.IdempotencyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardController.class)
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DashboardService dashboardService;

    @MockitoBean
    private IdempotencyService idempotencyService;

    @MockitoBean
    private IdempotencyInterceptor idempotencyInterceptor;

    @Test
    void getDashboard_returnsFullSnapshot() throws Exception {
        DashboardSnapshot snapshot = new DashboardSnapshot(
                Instant.parse("2026-06-16T00:00:00Z"),
                new TransactionStats(5, Map.of("SETTLED", 3L, "FAILED", 2L)),
                new WebhookQueueSummary(1, 0, 4, 0, 0),
                new ReconciliationSummary(10, 1, 2, new BigDecimal("50.00")),
                List.of(),
                List.of()
        );

        when(dashboardService.getSnapshot()).thenReturn(snapshot);

        mockMvc.perform(get("/api/v1/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionStats.total").value(5))
                .andExpect(jsonPath("$.transactionStats.byStatus.SETTLED").value(3))
                .andExpect(jsonPath("$.webhookQueueSummary.pending").value(1))
                .andExpect(jsonPath("$.reconciliationSummary.matched").value(10))
                .andExpect(jsonPath("$.reconciliationSummary.totalDiscrepancyAmount").value(50.00));
    }

    @Test
    void getTransactionStats_returnsStats() throws Exception {
        TransactionStats stats = new TransactionStats(3, Map.of("SETTLED", 2L, "FAILED", 1L));
        when(dashboardService.getTransactionStats()).thenReturn(stats);

        mockMvc.perform(get("/api/v1/admin/transactions/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.byStatus.SETTLED").value(2));
    }

    @Test
    void getGatewayHealth_returnsList() throws Exception {
        GatewayHealthSummary health = new GatewayHealthSummary(
                "razorpay", "UPI", "HEALTHY", "CLOSED",
                new BigDecimal("99.50"), 120L, 200, 1, Instant.parse("2026-06-16T00:00:00Z")
        );
        when(dashboardService.getGatewayHealthSummaries()).thenReturn(List.of(health));

        mockMvc.perform(get("/api/v1/admin/gateways/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gatewayName").value("razorpay"))
                .andExpect(jsonPath("$[0].successRate").value(99.50))
                .andExpect(jsonPath("$[0].circuitBreakerState").value("CLOSED"));
    }

    @Test
    void getCircuitBreakers_returnsList() throws Exception {
        CircuitBreakerSummary cb = new CircuitBreakerSummary("stripe", "CARD", "CLOSED", true);
        when(dashboardService.getCircuitBreakerSummaries()).thenReturn(List.of(cb));

        mockMvc.perform(get("/api/v1/admin/gateways/circuit-breakers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gatewayName").value("stripe"))
                .andExpect(jsonPath("$[0].state").value("CLOSED"))
                .andExpect(jsonPath("$[0].callPermitted").value(true));
    }

    @Test
    void getWebhookSummary_returnsCounts() throws Exception {
        WebhookQueueSummary summary = new WebhookQueueSummary(2, 1, 10, 0, 0);
        when(dashboardService.getWebhookQueueSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/admin/webhooks/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(2))
                .andExpect(jsonPath("$.retrying").value(1))
                .andExpect(jsonPath("$.completed").value(10));
    }

    @Test
    void getReconciliationSummary_returnsCounts() throws Exception {
        ReconciliationSummary summary = new ReconciliationSummary(50, 3, 5, new BigDecimal("150.75"));
        when(dashboardService.getReconciliationSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/admin/reconciliation/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matched").value(50))
                .andExpect(jsonPath("$.mismatched").value(3))
                .andExpect(jsonPath("$.totalDiscrepancyAmount").value(150.75));
    }
}
