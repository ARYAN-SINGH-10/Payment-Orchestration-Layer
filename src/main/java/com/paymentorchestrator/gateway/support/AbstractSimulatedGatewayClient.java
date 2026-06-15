package com.paymentorchestrator.gateway.support;

import com.paymentorchestrator.exception.GatewayProcessingException;
import com.paymentorchestrator.exception.GatewayTimeoutException;
import com.paymentorchestrator.exception.GatewayUnavailableException;
import com.paymentorchestrator.gateway.GatewayClient;
import com.paymentorchestrator.gateway.dto.GatewayCaptureRequest;
import com.paymentorchestrator.gateway.dto.GatewayCaptureResponse;
import com.paymentorchestrator.gateway.dto.GatewayPaymentRequest;
import com.paymentorchestrator.gateway.dto.GatewayPaymentResponse;
import com.paymentorchestrator.gateway.dto.GatewayRefundRequest;
import com.paymentorchestrator.gateway.dto.GatewayRefundResponse;
import com.paymentorchestrator.gateway.dto.GatewayResultStatus;
import com.paymentorchestrator.gateway.dto.GatewayStatusRequest;
import com.paymentorchestrator.gateway.dto.GatewayStatusResponse;
import com.paymentorchestrator.gateway.simulation.GatewaySimulationEngine;
import com.paymentorchestrator.gateway.simulation.GatewaySimulationOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.UUID;

public abstract class AbstractSimulatedGatewayClient implements GatewayClient {

    private final Logger log = LoggerFactory.getLogger(getClass());
    private final GatewaySimulationEngine simulationEngine;

    protected AbstractSimulatedGatewayClient(GatewaySimulationEngine simulationEngine) {
        this.simulationEngine = simulationEngine;
    }

    protected abstract String getReferencePrefix();

    @Override
    public GatewayPaymentResponse authorizePayment(GatewayPaymentRequest request) {
        log.info("[traceId={}] Authorizing payment via {} for merchantOrderId={}",
                request.getTraceId(), getGatewayName(), request.getMerchantOrderId());
        return executeOperation(
                request.getTraceId(),
                request.getMerchantOrderId(),
                request.getAmount(),
                request.getCurrency(),
                "authorize",
                () -> GatewayPaymentResponse.builder()
                        .gatewayReferenceId(generateReferenceId())
                        .status(GatewayResultStatus.SUCCESS)
                        .message("Payment authorized successfully")
                        .traceId(request.getTraceId())
                        .gatewayName(getGatewayName())
                        .amount(request.getAmount())
                        .currency(request.getCurrency())
                        .build(),
                () -> GatewayPaymentResponse.builder()
                        .gatewayReferenceId(generateReferenceId())
                        .status(GatewayResultStatus.FAILED)
                        .message("Payment authorization declined by " + getGatewayName())
                        .traceId(request.getTraceId())
                        .gatewayName(getGatewayName())
                        .amount(request.getAmount())
                        .currency(request.getCurrency())
                        .build());
    }

    @Override
    public GatewayCaptureResponse capturePayment(GatewayCaptureRequest request) {
        log.info("[traceId={}] Capturing payment via {} for gatewayReferenceId={}",
                request.getTraceId(), getGatewayName(), request.getGatewayReferenceId());
        return executeOperation(
                request.getTraceId(),
                request.getMerchantOrderId(),
                request.getAmount(),
                request.getCurrency(),
                "capture",
                () -> GatewayCaptureResponse.builder()
                        .gatewayReferenceId(request.getGatewayReferenceId())
                        .status(GatewayResultStatus.SUCCESS)
                        .message("Payment captured successfully")
                        .traceId(request.getTraceId())
                        .gatewayName(getGatewayName())
                        .capturedAmount(request.getAmount())
                        .currency(request.getCurrency())
                        .build(),
                () -> GatewayCaptureResponse.builder()
                        .gatewayReferenceId(request.getGatewayReferenceId())
                        .status(GatewayResultStatus.FAILED)
                        .message("Payment capture failed at " + getGatewayName())
                        .traceId(request.getTraceId())
                        .gatewayName(getGatewayName())
                        .capturedAmount(request.getAmount())
                        .currency(request.getCurrency())
                        .build());
    }

    @Override
    public GatewayRefundResponse refundPayment(GatewayRefundRequest request) {
        log.info("[traceId={}] Refunding payment via {} for gatewayReferenceId={}",
                request.getTraceId(), getGatewayName(), request.getGatewayReferenceId());
        return executeOperation(
                request.getTraceId(),
                request.getMerchantOrderId(),
                request.getAmount(),
                request.getCurrency(),
                "refund",
                () -> GatewayRefundResponse.builder()
                        .gatewayReferenceId(request.getGatewayReferenceId())
                        .refundReferenceId(generateReferenceId("rfnd"))
                        .status(GatewayResultStatus.SUCCESS)
                        .message("Refund processed successfully")
                        .traceId(request.getTraceId())
                        .gatewayName(getGatewayName())
                        .refundedAmount(request.getAmount())
                        .currency(request.getCurrency())
                        .build(),
                () -> GatewayRefundResponse.builder()
                        .gatewayReferenceId(request.getGatewayReferenceId())
                        .refundReferenceId(generateReferenceId("rfnd"))
                        .status(GatewayResultStatus.FAILED)
                        .message("Refund failed at " + getGatewayName())
                        .traceId(request.getTraceId())
                        .gatewayName(getGatewayName())
                        .refundedAmount(request.getAmount())
                        .currency(request.getCurrency())
                        .build());
    }

    @Override
    public GatewayStatusResponse getPaymentStatus(GatewayStatusRequest request) {
        log.info("[traceId={}] Fetching payment status via {} for gatewayReferenceId={}",
                request.getTraceId(), getGatewayName(), request.getGatewayReferenceId());
        simulationEngine.simulateLatency();
        return GatewayStatusResponse.builder()
                .gatewayReferenceId(request.getGatewayReferenceId())
                .status(GatewayResultStatus.SUCCESS)
                .message("Payment status retrieved successfully")
                .traceId(request.getTraceId())
                .gatewayName(getGatewayName())
                .paymentStatus("AUTHORIZED")
                .build();
    }

    protected String generateReferenceId() {
        return generateReferenceId(getReferencePrefix());
    }

    protected String generateReferenceId(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private <T> T executeOperation(
            String traceId,
            String merchantOrderId,
            BigDecimal amount,
            String currency,
            String operation,
            SuccessResponseSupplier<T> onSuccess,
            SuccessResponseSupplier<T> onFailure) {
        simulationEngine.simulateLatency();
        GatewaySimulationOutcome outcome = simulationEngine.resolveOutcome(amount, merchantOrderId);

        return switch (outcome) {
            case SUCCESS -> onSuccess.get();
            case FAILURE -> onFailure.get();
            case TIMEOUT -> throw new GatewayTimeoutException(
                    getGatewayName() + " " + operation + " timed out", traceId, getGatewayName());
            case UNAVAILABLE -> throw new GatewayUnavailableException(
                    getGatewayName() + " is currently unavailable", traceId, getGatewayName());
        };
    }

    protected GatewayProcessingException processingException(String message, String traceId) {
        return new GatewayProcessingException(message, traceId, getGatewayName());
    }

    @FunctionalInterface
    private interface SuccessResponseSupplier<T> {
        T get();
    }
}
