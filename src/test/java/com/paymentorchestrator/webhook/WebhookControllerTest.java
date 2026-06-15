package com.paymentorchestrator.webhook;

import com.paymentorchestrator.entity.DeadLetterQueue;
import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.exception.WebhookSignatureValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.HashMap;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WebhookController.class)
class WebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WebhookService webhookService;

    @MockBean
    private DeadLetterQueueService deadLetterQueueService;

    @MockBean
    private com.paymentorchestrator.idempotency.IdempotencyService idempotencyService;

    @MockBean
    private com.paymentorchestrator.idempotency.IdempotencyInterceptor idempotencyInterceptor;

    @Test
    void razorpayWebhookSuccess() throws Exception {
        String payload = "{\"event\":\"payment.captured\"}";
        String signature = "razorpay_sig";

        mockMvc.perform(post("/api/v1/webhooks/razorpay")
                        .content(payload)
                        .header("X-Razorpay-Signature", signature)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(webhookService).processWebhook("razorpay", payload, signature);
    }

    @Test
    void razorpayWebhookInvalidSignature() throws Exception {
        String payload = "{\"event\":\"payment.captured\"}";
        String signature = "invalid_sig";

        doThrow(new WebhookSignatureValidationException("Signature mismatch"))
                .when(webhookService).processWebhook("razorpay", payload, signature);

        mockMvc.perform(post("/api/v1/webhooks/razorpay")
                        .content(payload)
                        .header("X-Razorpay-Signature", signature)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void stripeWebhookSuccess() throws Exception {
        String payload = "{\"type\":\"payment_intent.succeeded\"}";
        String signature = "stripe_sig";

        mockMvc.perform(post("/api/v1/webhooks/stripe")
                        .content(payload)
                        .header("Stripe-Signature", signature)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(webhookService).processWebhook("stripe", payload, signature);
    }

    @Test
    void payUWebhookSuccess() throws Exception {
        String payload = "{\"status\":\"success\"}";
        String signature = "payu_sig";

        mockMvc.perform(post("/api/v1/webhooks/payu")
                        .content(payload)
                        .header("X-Payu-Signature", signature)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(webhookService).processWebhook("payu", payload, signature);
    }

    @Test
    void upiWebhookSuccess() throws Exception {
        String payload = "{\"status\":\"SUCCESS\"}";
        String signature = "upi_sig";

        mockMvc.perform(post("/api/v1/webhooks/upi")
                        .content(payload)
                        .header("X-Upi-Signature", signature)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(webhookService).processWebhook("upi", payload, signature);
    }

    @Test
    void replayDlqEventSuccess() throws Exception {
        mockMvc.perform(post("/api/v1/webhooks/dlq/123/replay")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(deadLetterQueueService).replayEvent(123L);
    }

    @Test
    void getQueuedEventsSuccess() throws Exception {
        when(webhookService.getQueuedEvents()).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/webhooks/monitoring/queue")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(webhookService).getQueuedEvents();
    }

    @Test
    void getDlqEventsSuccess() throws Exception {
        when(deadLetterQueueService.getAllDlqEvents()).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/webhooks/monitoring/dlq")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(deadLetterQueueService).getAllDlqEvents();
    }

    @Test
    void getWebhookStatsSuccess() throws Exception {
        when(webhookService.getWebhookStats()).thenReturn(new HashMap<>());

        mockMvc.perform(get("/api/v1/webhooks/monitoring/stats")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(webhookService).getWebhookStats();
    }
}
