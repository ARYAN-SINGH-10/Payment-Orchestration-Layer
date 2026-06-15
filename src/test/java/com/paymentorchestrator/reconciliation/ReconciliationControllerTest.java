package com.paymentorchestrator.reconciliation;

import com.paymentorchestrator.entity.ReconciliationLog;
import com.paymentorchestrator.entity.ReconciliationStatus;
import com.paymentorchestrator.exception.TransactionNotFoundException;
import com.paymentorchestrator.idempotency.IdempotencyInterceptor;
import com.paymentorchestrator.idempotency.IdempotencyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReconciliationController.class)
class ReconciliationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReconciliationService reconciliationService;

    @MockBean
    private IdempotencyService idempotencyService;

    @MockBean
    private IdempotencyInterceptor idempotencyInterceptor;

    // -----------------------------------------------------------------------
    // POST /api/v1/reconciliation/{id}
    // -----------------------------------------------------------------------

    @Test
    void reconcileById_returns200WithLog() throws Exception {
        ReconciliationLog log = buildLog(ReconciliationStatus.MATCHED, BigDecimal.ZERO);
        when(reconciliationService.reconcileById(1L)).thenReturn(log);

        mockMvc.perform(post("/api/v1/reconciliation/1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MATCHED"));
    }

    @Test
    void reconcileById_notFound_returns404() throws Exception {
        when(reconciliationService.reconcileById(99L))
                .thenThrow(new TransactionNotFoundException("Not found"));

        mockMvc.perform(post("/api/v1/reconciliation/99")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    // -----------------------------------------------------------------------
    // POST /api/v1/reconciliation/reference/{refId}
    // -----------------------------------------------------------------------

    @Test
    void reconcileByReference_returns200WithLog() throws Exception {
        ReconciliationLog log = buildLog(ReconciliationStatus.MISMATCHED, new BigDecimal("50.00"));
        when(reconciliationService.reconcile("pay_test123")).thenReturn(log);

        mockMvc.perform(post("/api/v1/reconciliation/reference/pay_test123")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MISMATCHED"));
    }

    // -----------------------------------------------------------------------
    // POST /api/v1/reconciliation/batch
    // -----------------------------------------------------------------------

    @Test
    void reconcileBatch_defaultHoursBack_returns200() throws Exception {
        when(reconciliationService.reconcileAll(anyInt())).thenReturn(5);

        mockMvc.perform(post("/api/v1/reconciliation/batch")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reconciled").value(5))
                .andExpect(jsonPath("$.hoursBack").value(24));
    }

    @Test
    void reconcileBatch_customHoursBack_passesCorrectParam() throws Exception {
        when(reconciliationService.reconcileAll(48)).thenReturn(10);

        mockMvc.perform(post("/api/v1/reconciliation/batch")
                        .param("hoursBack", "48")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reconciled").value(10))
                .andExpect(jsonPath("$.hoursBack").value(48));
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/reconciliation/{id}/logs
    // -----------------------------------------------------------------------

    @Test
    void getLogs_returnsListOfLogs() throws Exception {
        ReconciliationLog log1 = buildLog(ReconciliationStatus.MATCHED, BigDecimal.ZERO);
        ReconciliationLog log2 = buildLog(ReconciliationStatus.MISMATCHED, new BigDecimal("25.00"));
        when(reconciliationService.getReconciliationLogs(5L)).thenReturn(List.of(log1, log2));

        mockMvc.perform(get("/api/v1/reconciliation/5/logs")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/reconciliation/discrepancies
    // -----------------------------------------------------------------------

    @Test
    void getDiscrepancies_returnsMismatchedLogs() throws Exception {
        ReconciliationLog mismatch = buildLog(ReconciliationStatus.MISMATCHED, new BigDecimal("100.00"));
        when(reconciliationService.getDiscrepancies()).thenReturn(List.of(mismatch));

        mockMvc.perform(get("/api/v1/reconciliation/discrepancies")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("MISMATCHED"));
    }

    @Test
    void getDiscrepancies_emptyList_returns200() throws Exception {
        when(reconciliationService.getDiscrepancies()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/reconciliation/discrepancies")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private ReconciliationLog buildLog(ReconciliationStatus status, BigDecimal discrepancy) {
        ReconciliationLog log = new ReconciliationLog();
        log.setStatus(status);
        log.setDiscrepancyAmount(discrepancy);
        log.setNotes("Test log");
        log.setReconciledAt(Instant.now());
        return log;
    }
}
