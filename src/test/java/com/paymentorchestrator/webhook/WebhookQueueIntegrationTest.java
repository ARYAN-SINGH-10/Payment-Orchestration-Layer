package com.paymentorchestrator.webhook;

import com.paymentorchestrator.audit.AuditService;
import com.paymentorchestrator.entity.DeadLetterQueue;
import com.paymentorchestrator.entity.ProcessedWebhookEvent;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.entity.WebhookQueue;
import com.paymentorchestrator.exception.TransactionNotFoundException;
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

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookQueueIntegrationTest {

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

    @BeforeEach
    void setUp() {
        webhookProcessor = new WebhookProcessor();
        ReflectionTestUtils.setField(webhookProcessor, "razorpaySecret", razorpaySecret);
        ReflectionTestUtils.setField(webhookProcessor, "stripeSecret", "stripe_secret");
        ReflectionTestUtils.setField(webhookProcessor, "payuSecret", "payu_secret");
        ReflectionTestUtils.setField(webhookProcessor, "upiSecret", "upi_secret");

        lenient().when(webhookQueueRepository.save(any(WebhookQueue.class)))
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
    void testProcessPendingRetriesSuccess() {
        // Prepare a failed webhook queue event
        WebhookQueue record = WebhookQueue.builder()
                .id(101L)
                .eventId("evt_101")
                .provider("razorpay")
                .payload("{\"id\":\"evt_101\",\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_rzp_ref\",\"order_id\":\"order_rzp_merchant\"}}}}")
                .signatureHeader("a7ee7e11877bf6623a98e2b47b8d20ea5fcc0098e0ae4d06854874143e5ad295")
                .retryCount(1)
                .status("RETRYING")
                .nextAttemptAt(Instant.now().minusSeconds(10))
                .build();

        Transaction transaction = Transaction.builder()
                .id(1L)
                .merchantOrderId("order_rzp_merchant")
                .gatewayReferenceId("pay_rzp_ref")
                .status(TransactionStatus.CREATED)
                .stateLogs(new java.util.ArrayList<>())
                .build();

        when(webhookQueueRepository.findByStatusInAndNextAttemptAtLessThanEqual(anyList(), any(Instant.class)))
                .thenReturn(List.of(record));
        when(transactionRepository.findByGatewayReferenceId("pay_rzp_ref")).thenReturn(Optional.of(transaction));

        webhookService.processPendingRetries();

        // Should complete and update status to COMPLETED
        assertEquals("COMPLETED", record.getStatus());
        verify(transactionStateMachineService).transition(transaction, TransactionStatus.SETTLED, "Razorpay webhook event: payment.captured");
        verify(processedWebhookEventRepository).save(any(ProcessedWebhookEvent.class));
    }

    @Test
    void testProcessPendingRetriesBackoffCalculation() {
        // Prepare a retry record that fails again (e.g., transaction still not found)
        WebhookQueue record = WebhookQueue.builder()
                .id(102L)
                .eventId("evt_102")
                .provider("razorpay")
                .payload("{\"id\":\"evt_102\",\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_rzp_ref\",\"order_id\":\"order_rzp_merchant\"}}}}")
                .signatureHeader("a7ee7e11877bf6623a98e2b47b8d20ea5fcc0098e0ae4d06854874143e5ad295")
                .retryCount(1)
                .status("RETRYING")
                .nextAttemptAt(Instant.now().minusSeconds(10))
                .build();

        when(webhookQueueRepository.findByStatusInAndNextAttemptAtLessThanEqual(anyList(), any(Instant.class)))
                .thenReturn(List.of(record));
        // Force failure: Transaction not found
        when(transactionRepository.findByGatewayReferenceId("pay_rzp_ref")).thenReturn(Optional.empty());

        webhookService.processPendingRetries();

        // Increment retryCount to 2
        assertEquals(2, record.getRetryCount());
        assertEquals("RETRYING", record.getStatus());
        // nextAttemptAt should be in the future (backoff for retryCount=2 is 2^1 = 2 seconds)
        assertTrue(record.getNextAttemptAt().isAfter(Instant.now().plusMillis(500)));
        assertEquals("No transaction found matching webhook payload", record.getLastError());
    }

    @Test
    void testProcessPendingRetriesMovesToDlqAfterMaxRetries() {
        // Prepare a record already at retryCount = 2 (about to fail for retryCount = 3)
        WebhookQueue record = WebhookQueue.builder()
                .id(103L)
                .eventId("evt_103")
                .provider("razorpay")
                .payload("{\"id\":\"evt_103\",\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_rzp_ref\",\"order_id\":\"order_rzp_merchant\"}}}}")
                .signatureHeader("a7ee7e11877bf6623a98e2b47b8d20ea5fcc0098e0ae4d06854874143e5ad295")
                .retryCount(2)
                .status("RETRYING")
                .nextAttemptAt(Instant.now().minusSeconds(10))
                .build();

        when(webhookQueueRepository.findByStatusInAndNextAttemptAtLessThanEqual(anyList(), any(Instant.class)))
                .thenReturn(List.of(record));
        when(transactionRepository.findByGatewayReferenceId("pay_rzp_ref")).thenReturn(Optional.empty());

        webhookService.processPendingRetries();

        // Should update record to FAILED_DLQ
        assertEquals("FAILED_DLQ", record.getStatus());
        assertEquals(3, record.getRetryCount());
        // Verify DLQ service is invoked
        verify(deadLetterQueueService).moveToDlq(record, "No transaction found matching webhook payload");
    }
}
