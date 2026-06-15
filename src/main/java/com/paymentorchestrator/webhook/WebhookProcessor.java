package com.paymentorchestrator.webhook;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.exception.WebhookSignatureValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

@Component
public class WebhookProcessor {

    private static final Logger log = LoggerFactory.getLogger(WebhookProcessor.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${webhook.razorpay.secret:razorpay_secret_123}")
    private String razorpaySecret;

    @Value("${webhook.stripe.secret:stripe_secret_123}")
    private String stripeSecret;

    @Value("${webhook.payu.secret:payu_secret_123}")
    private String payuSecret;

    @Value("${webhook.upi.secret:upi_secret_123}")
    private String upiSecret;

    public WebhookProcessingResult process(String provider, String payload, String signatureHeader) {
        log.info("Processing webhook for provider={}, signature={}", provider, signatureHeader);
        validateSignature(provider, payload, signatureHeader);
        return parsePayload(provider, payload);
    }

    /**
     * Parse the webhook payload without re-validating the signature.
     * <p>
     * Use this during retry processing: the signature was already validated
     * when the event was first received. Re-validating from a stored record
     * would always fail because the original request-level context is gone.
     * </p>
     */
    public WebhookProcessingResult parsePayload(String provider, String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            switch (provider.toLowerCase()) {
                case "stripe":
                    return processStripe(root);
                case "razorpay":
                    return processRazorpay(root);
                case "payu":
                    return processPayU(root);
                case "upi":
                    return processUpi(root);
                default:
                    throw new IllegalArgumentException("Unknown webhook provider: " + provider);
            }
        } catch (Exception ex) {
            log.error("Failed to parse webhook payload for provider={}", provider, ex);
            throw new IllegalArgumentException("Invalid JSON payload for webhook provider: " + provider, ex);
        }
    }

    private void validateSignature(String provider, String payload, String signatureHeader) {
        if (signatureHeader == null || signatureHeader.trim().isEmpty()) {
            throw new WebhookSignatureValidationException("Missing signature header for provider: " + provider);
        }

        switch (provider.toLowerCase()) {
            case "stripe":
                validateStripeSignature(payload, signatureHeader);
                break;
            case "razorpay":
                validateHmacSignature(payload, signatureHeader, razorpaySecret, "Razorpay");
                break;
            case "payu":
                validateHmacSignature(payload, signatureHeader, payuSecret, "PayU");
                break;
            case "upi":
                validateHmacSignature(payload, signatureHeader, upiSecret, "UPI");
                break;
            default:
                throw new IllegalArgumentException("Unknown webhook provider: " + provider);
        }
    }

    private void validateHmacSignature(String payload, String signatureHeader, String secret, String providerName) {
        String computed = calculateHmacSha256(payload, secret);
        if (!computed.equalsIgnoreCase(signatureHeader)) {
            log.warn("{} signature mismatch. Header: {}, Computed: {}", providerName, signatureHeader, computed);
            throw new WebhookSignatureValidationException(providerName + " signature mismatch");
        }
    }

    private void validateStripeSignature(String payload, String signatureHeader) {
        String t = null;
        String v1 = null;
        String[] parts = signatureHeader.split(",");
        for (String part : parts) {
            String[] keyValue = part.trim().split("=");
            if (keyValue.length == 2) {
                if ("t".equals(keyValue[0])) {
                    t = keyValue[1];
                } else if ("v1".equals(keyValue[0])) {
                    v1 = keyValue[1];
                }
            }
        }

        if (t == null || v1 == null) {
            throw new WebhookSignatureValidationException("Invalid Stripe signature header format");
        }

        String signedPayload = t + "." + payload;
        String computed = calculateHmacSha256(signedPayload, stripeSecret);
        if (!computed.equalsIgnoreCase(v1)) {
            log.warn("Stripe signature mismatch. Header v1: {}, Computed: {}", v1, computed);
            throw new WebhookSignatureValidationException("Stripe signature mismatch");
        }
    }

    private WebhookProcessingResult processStripe(JsonNode root) {
        String eventId = root.path("id").asText();
        String eventType = root.path("type").asText();
        JsonNode dataObj = root.path("data").path("object");
        String gatewayRefId = dataObj.path("id").asText();
        String merchantOrderId = dataObj.path("metadata").path("merchantOrderId").asText();

        TransactionStatus targetStatus;
        String reason = "Stripe webhook event: " + eventType;

        if ("payment_intent.succeeded".equals(eventType)) {
            targetStatus = TransactionStatus.SETTLED;
        } else if ("payment_intent.payment_failed".equals(eventType)) {
            targetStatus = TransactionStatus.FAILED;
        } else if ("charge.refunded".equals(eventType)) {
            targetStatus = TransactionStatus.REFUNDED;
        } else {
            // Default mapping fallback for other Stripe statuses
            String status = dataObj.path("status").asText();
            if ("succeeded".equals(status)) {
                targetStatus = TransactionStatus.SETTLED;
            } else if ("failed".equals(status)) {
                targetStatus = TransactionStatus.FAILED;
            } else {
                throw new IllegalArgumentException("Unhandled Stripe event type: " + eventType);
            }
        }

        return new WebhookProcessingResult(eventId, "stripe", eventType, gatewayRefId, merchantOrderId, targetStatus, reason);
    }

    private WebhookProcessingResult processRazorpay(JsonNode root) {
        // Razorpay event ID is the main 'id' or if it contains 'event_id'
        String eventId = root.has("id") ? root.path("id").asText() : root.path("event_id").asText();
        String eventType = root.path("event").asText();
        JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
        String gatewayRefId = paymentEntity.path("id").asText();
        String merchantOrderId = paymentEntity.path("order_id").asText();

        TransactionStatus targetStatus;
        String reason = "Razorpay webhook event: " + eventType;

        if ("payment.captured".equals(eventType) || "payment.settled".equals(eventType)) {
            targetStatus = TransactionStatus.SETTLED;
        } else if ("payment.failed".equals(eventType)) {
            targetStatus = TransactionStatus.FAILED;
        } else if ("refund.processed".equals(eventType)) {
            targetStatus = TransactionStatus.REFUNDED;
        } else {
            throw new IllegalArgumentException("Unhandled Razorpay event type: " + eventType);
        }

        return new WebhookProcessingResult(eventId, "razorpay", eventType, gatewayRefId, merchantOrderId, targetStatus, reason);
    }

    private WebhookProcessingResult processPayU(JsonNode root) {
        // PayU event ID can be mihpayid (gateway ref) or transaction txnid
        String eventId = root.path("mihpayid").asText();
        if (eventId.isEmpty()) {
            eventId = root.path("txnid").asText();
        }
        String eventType = root.path("status").asText();
        String gatewayRefId = root.path("mihpayid").asText();
        String merchantOrderId = root.path("txnid").asText();

        TransactionStatus targetStatus;
        String reason = "PayU webhook event status: " + eventType;

        if ("success".equalsIgnoreCase(eventType) || "captured".equalsIgnoreCase(eventType)) {
            targetStatus = TransactionStatus.SETTLED;
        } else if ("failed".equalsIgnoreCase(eventType) || "failure".equalsIgnoreCase(eventType)) {
            targetStatus = TransactionStatus.FAILED;
        } else if ("refunded".equalsIgnoreCase(eventType)) {
            targetStatus = TransactionStatus.REFUNDED;
        } else {
            throw new IllegalArgumentException("Unhandled PayU event status: " + eventType);
        }

        return new WebhookProcessingResult(eventId, "payu", eventType, gatewayRefId, merchantOrderId, targetStatus, reason);
    }

    private WebhookProcessingResult processUpi(JsonNode root) {
        String eventId = root.path("upiTxnId").asText();
        if (eventId.isEmpty()) {
            eventId = root.path("txnId").asText();
        }
        String eventType = root.path("status").asText();
        String gatewayRefId = root.path("upiTxnId").asText();
        String merchantOrderId = root.path("merchantOrderId").asText();
        if (merchantOrderId.isEmpty()) {
            merchantOrderId = root.path("txnId").asText();
        }

        TransactionStatus targetStatus;
        String reason = "UPI webhook event status: " + eventType;

        if ("SUCCESS".equalsIgnoreCase(eventType) || "COMPLETED".equalsIgnoreCase(eventType)) {
            targetStatus = TransactionStatus.SETTLED;
        } else if ("FAILED".equalsIgnoreCase(eventType) || "FAILURE".equalsIgnoreCase(eventType)) {
            targetStatus = TransactionStatus.FAILED;
        } else if ("REFUNDED".equalsIgnoreCase(eventType)) {
            targetStatus = TransactionStatus.REFUNDED;
        } else {
            throw new IllegalArgumentException("Unhandled UPI event status: " + eventType);
        }

        return new WebhookProcessingResult(eventId, "upi", eventType, gatewayRefId, merchantOrderId, targetStatus, reason);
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
            throw new RuntimeException("Failed to calculate HMAC-SHA256 signature", e);
        }
    }
}
