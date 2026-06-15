package com.paymentorchestrator.webhook;

import com.paymentorchestrator.audit.AuditService;
import com.paymentorchestrator.entity.ProcessedWebhookEvent;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.exception.WebhookSignatureValidationException;
import com.paymentorchestrator.repository.ProcessedWebhookEventRepository;
import com.paymentorchestrator.repository.TransactionRepository;
import com.paymentorchestrator.repository.WebhookQueueRepository;
import com.paymentorchestrator.statemachine.TransactionStateMachineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookServiceImplTest {

    private WebhookProcessor webhookProcessor;
    private WebhookServiceImpl webhookService;

    @Mock
    private ProcessedWebhookEventRepository processedWebhookEventRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private TransactionStateMachineService transactionStateMachineService;
    @Mock
    private AuditService auditService;
    @Mock
    private WebhookQueueRepository webhookQueueRepository;
    @Mock
    private DeadLetterQueueService deadLetterQueueService;

    private final String razorpaySecret = "razorpay_secret_123";
    private final String stripeSecret = "stripe_secret_123";
    private final String payuSecret = "payu_secret_123";
    private final String upiSecret = "upi_secret_123";

    @BeforeEach
    void setUp() {
        webhookProcessor = new WebhookProcessor();
        ReflectionTestUtils.setField(webhookProcessor, "razorpaySecret", razorpaySecret);
        ReflectionTestUtils.setField(webhookProcessor, "stripeSecret", stripeSecret);
        ReflectionTestUtils.setField(webhookProcessor, "payuSecret", payuSecret);
        ReflectionTestUtils.setField(webhookProcessor, "upiSecret", upiSecret);

        // Stub save methods to return passed entities
        org.mockito.Mockito.lenient().when(webhookQueueRepository.saveAndFlush(any(WebhookQueue.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        org.mockito.Mockito.lenient().when(webhookQueueRepository.save(any(WebhookQueue.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        webhookService = new WebhookServiceImpl(
                webhookProcessor,
                processedWebhookEventRepository,
                transactionRepository,
                transactionStateMachineService,
                auditService,
                webhookQueueRepository,
                deadLetterQueueService
        );
    }

    @Test
    void testRazorpayWebhookValidationSuccessAndProcessing() {
        String payload = "{" +
                "\"id\":\"evt_rzp_123\"," +
                "\"event\":\"payment.captured\"," +
                "\"payload\":{" +
                "\"payment\":{" +
                "\"entity\":{" +
                "\"id\":\"pay_rzp_ref\"," +
                "\"order_id\":\"order_rzp_merchant\"" +
                "}" +
                "}" +
                "}" +
                "}";

        String signature = calculateHmacSha256(payload, razorpaySecret);

        Transaction transaction = Transaction.builder()
                .id(1L)
                .merchantOrderId("order_rzp_merchant")
                .gatewayReferenceId("pay_rzp_ref")
                .status(TransactionStatus.CREATED)
                .stateLogs(new java.util.ArrayList<>())
                .build();

        when(processedWebhookEventRepository.findByEventId("evt_rzp_123")).thenReturn(Optional.empty());
        when(transactionRepository.findByGatewayReferenceId("pay_rzp_ref")).thenReturn(Optional.of(transaction));

        webhookService.processWebhook("razorpay", payload, signature);

        // Verification of sequential transitions
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.PROCESSING, "Razorpay webhook event: payment.captured");
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.AUTHORIZED, "Razorpay webhook event: payment.captured");
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.CAPTURED, "Razorpay webhook event: payment.captured");
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.SETTLED, "Razorpay webhook event: payment.captured");

        // Verification of ProcessedWebhookEvent persistence
        ArgumentCaptor<ProcessedWebhookEvent> eventCaptor = ArgumentCaptor.forClass(ProcessedWebhookEvent.class);
        verify(processedWebhookEventRepository).save(eventCaptor.capture());
        ProcessedWebhookEvent savedEvent = eventCaptor.getValue();
        assertEquals("evt_rzp_123", savedEvent.getEventId());
        assertEquals("razorpay", savedEvent.getProvider());
        assertEquals("payment.captured", savedEvent.getEventType());
        assertEquals(payload, savedEvent.getPayload());

        // Verification of Audit Log
        verify(auditService).log("TRANSACTION", "1", "WEBHOOK_STATUS_UPDATE_SETTLED");
    }

    @Test
    void testStripeWebhookValidationSuccessAndProcessing() {
        String payload = "{" +
                "\"id\":\"evt_str_123\"," +
                "\"type\":\"payment_intent.succeeded\"," +
                "\"data\":{" +
                "\"object\":{" +
                "\"id\":\"pi_str_ref\"," +
                "\"metadata\":{" +
                "\"merchantOrderId\":\"order_str_merchant\"" +
                "}" +
                "}" +
                "}" +
                "}";

        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String signedPayload = t + "." + payload;
        String stripeSig = "t=" + t + ",v1=" + calculateHmacSha256(signedPayload, stripeSecret);

        Transaction transaction = Transaction.builder()
                .id(2L)
                .merchantOrderId("order_str_merchant")
                .gatewayReferenceId("pi_str_ref")
                .status(TransactionStatus.PROCESSING)
                .stateLogs(new java.util.ArrayList<>())
                .build();

        when(processedWebhookEventRepository.findByEventId("evt_str_123")).thenReturn(Optional.empty());
        when(transactionRepository.findByGatewayReferenceId("pi_str_ref")).thenReturn(Optional.of(transaction));

        webhookService.processWebhook("stripe", payload, stripeSig);

        // Verification of sequential transitions (since current status is PROCESSING)
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.AUTHORIZED, "Stripe webhook event: payment_intent.succeeded");
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.CAPTURED, "Stripe webhook event: payment_intent.succeeded");
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.SETTLED, "Stripe webhook event: payment_intent.succeeded");
        verify(transactionStateMachineService, never()).transition(transaction, TransactionStatus.PROCESSING, "Stripe webhook event: payment_intent.succeeded");

        // Verification of Audit Log
        verify(auditService).log("TRANSACTION", "2", "WEBHOOK_STATUS_UPDATE_SETTLED");
    }

    @Test
    void testDuplicateWebhookEventHandling() {
        String payload = "{" +
                "\"id\":\"evt_dup_123\"," +
                "\"event\":\"payment.captured\"," +
                "\"payload\":{" +
                "\"payment\":{" +
                "\"entity\":{" +
                "\"id\":\"pay_rzp_ref\"," +
                "\"order_id\":\"order_rzp_merchant\"" +
                "}" +
                "}" +
                "}" +
                "}";

        String signature = calculateHmacSha256(payload, razorpaySecret);
        ProcessedWebhookEvent existingEvent = new ProcessedWebhookEvent();

        when(processedWebhookEventRepository.findByEventId("evt_dup_123")).thenReturn(Optional.of(existingEvent));

        // Processing should exit early and not throw/do anything
        webhookService.processWebhook("razorpay", payload, signature);

        verify(transactionRepository, never()).findByGatewayReferenceId(anyString());
        verify(transactionStateMachineService, never()).transition(any(Transaction.class), any(), anyString());
        verify(transactionStateMachineService, never()).transition(any(Long.class), any(), anyString());
        verify(processedWebhookEventRepository, never()).save(any());
        verify(auditService, never()).log(anyString(), anyString(), anyString());
    }

    @Test
    void testInvalidSignatureThrowsException() {
        String payload = "{\"id\":\"evt_err_123\"}";
        String signature = "invalid_signature";

        assertThrows(WebhookSignatureValidationException.class, () -> {
            webhookService.processWebhook("razorpay", payload, signature);
        });

        verify(processedWebhookEventRepository, never()).findByEventId(anyString());
    }

    @Test
    void testTransactionNotFound_schedulesRetryInsteadOfThrowing() {
        // When a transaction is not found during initial processing, the webhook
        // implementation MUST NOT propagate the exception (which would cause the
        // gateway to keep retrying the HTTP delivery). Instead, it queues the
        // event for internal retry with exponential backoff.
        String payload = "{" +
                "\"id\":\"evt_notfound_123\"," +
                "\"event\":\"payment.failed\"," +
                "\"payload\":{" +
                "\"payment\":{" +
                "\"entity\":{" +
                "\"id\":\"pay_notfound_ref\"," +
                "\"order_id\":\"order_notfound_merchant\"" +
                "}" +
                "}" +
                "}" +
                "}";

        String signature = calculateHmacSha256(payload, razorpaySecret);

        when(processedWebhookEventRepository.findByEventId("evt_notfound_123")).thenReturn(Optional.empty());
        when(transactionRepository.findByGatewayReferenceId("pay_notfound_ref")).thenReturn(Optional.empty());
        when(transactionRepository.findByMerchantOrderId("order_notfound_merchant")).thenReturn(Optional.empty());

        // Should NOT throw — exception is caught internally and queued for retry
        webhookService.processWebhook("razorpay", payload, signature);

        // No state transitions should have occurred
        verify(transactionStateMachineService, never()).transition(any(Transaction.class), any(), anyString());

        // Verify the queue record was saved with RETRYING status
        ArgumentCaptor<WebhookQueue> queueCaptor = ArgumentCaptor.forClass(WebhookQueue.class);
        verify(webhookQueueRepository).save(queueCaptor.capture());
        WebhookQueue savedRecord = queueCaptor.getValue();
        assertEquals("RETRYING", savedRecord.getStatus());
        assertEquals("No transaction found matching webhook payload", savedRecord.getLastError());
        assertEquals(1, savedRecord.getRetryCount());
    }

    private String calculateHmacSha256(String data, String key) {
        try {
            byte[] byteKey = key.getBytes(StandardCharsets.UTF_8);
            Mac sha256Hmac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(byteKey, "HmacSHA256");
            sha256Hmac.init(keySpec);
            byte[] macBytes = sha256Hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(macBytes.length * 2);
            for (byte b : macBytes) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
