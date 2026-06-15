package com.paymentorchestrator.webhook;

import com.paymentorchestrator.entity.DeadLetterQueue;
import com.paymentorchestrator.entity.WebhookQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

    private final WebhookService webhookService;
    private final DeadLetterQueueService deadLetterQueueService;

    public WebhookController(WebhookService webhookService, DeadLetterQueueService deadLetterQueueService) {
        this.webhookService = webhookService;
        this.deadLetterQueueService = deadLetterQueueService;
    }

    @PostMapping("/razorpay")
    public ResponseEntity<Void> handleRazorpayWebhook(
            @RequestBody String payload,
            @RequestHeader("X-Razorpay-Signature") String signature) {
        log.info("Received Razorpay webhook request");
        webhookService.processWebhook("razorpay", payload, signature);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/stripe")
    public ResponseEntity<Void> handleStripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String signature) {
        log.info("Received Stripe webhook request");
        webhookService.processWebhook("stripe", payload, signature);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/payu")
    public ResponseEntity<Void> handlePayUWebhook(
            @RequestBody String payload,
            @RequestHeader("X-Payu-Signature") String signature) {
        log.info("Received PayU webhook request");
        webhookService.processWebhook("payu", payload, signature);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/upi")
    public ResponseEntity<Void> handleUpiWebhook(
            @RequestBody String payload,
            @RequestHeader("X-Upi-Signature") String signature) {
        log.info("Received UPI webhook request");
        webhookService.processWebhook("upi", payload, signature);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/dlq/{id}/replay")
    public ResponseEntity<Void> replayDlqEvent(@PathVariable Long id) {
        log.info("Request received to replay DLQ event id={}", id);
        deadLetterQueueService.replayEvent(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/monitoring/queue")
    public ResponseEntity<List<WebhookQueue>> getQueuedEvents() {
        log.info("Request received to fetch all queued webhook events");
        return ResponseEntity.ok(webhookService.getQueuedEvents());
    }

    @GetMapping("/monitoring/dlq")
    public ResponseEntity<List<DeadLetterQueue>> getDlqEvents() {
        log.info("Request received to fetch all DLQ events");
        return ResponseEntity.ok(deadLetterQueueService.getAllDlqEvents());
    }

    @GetMapping("/monitoring/stats")
    public ResponseEntity<Map<String, Object>> getWebhookStats() {
        log.info("Request received to fetch webhook stats");
        return ResponseEntity.ok(webhookService.getWebhookStats());
    }
}
