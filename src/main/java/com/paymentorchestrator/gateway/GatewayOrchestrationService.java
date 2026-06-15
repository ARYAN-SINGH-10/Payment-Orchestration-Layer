package com.paymentorchestrator.gateway;

import com.paymentorchestrator.circuitbreaker.CircuitBreakerService;
import com.paymentorchestrator.dto.GatewayResponse;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.exception.GatewayException;
import com.paymentorchestrator.exception.GatewayProcessingException;
import com.paymentorchestrator.gateway.dto.GatewayCaptureRequest;
import com.paymentorchestrator.gateway.dto.GatewayCaptureResponse;
import com.paymentorchestrator.gateway.dto.GatewayPaymentRequest;
import com.paymentorchestrator.gateway.dto.GatewayPaymentResponse;
import com.paymentorchestrator.gateway.dto.GatewayRefundRequest;
import com.paymentorchestrator.gateway.dto.GatewayRefundResponse;
import com.paymentorchestrator.gateway.dto.GatewayResultStatus;
import com.paymentorchestrator.gateway.dto.GatewayStatusRequest;
import com.paymentorchestrator.gateway.dto.GatewayStatusResponse;
import com.paymentorchestrator.repository.TransactionRepository;
import com.paymentorchestrator.statemachine.TransactionStateMachineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class GatewayOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(GatewayOrchestrationService.class);

    private final GatewayClientRegistry gatewayClientRegistry;
    private final TransactionStateMachineService transactionStateMachineService;
    private final TransactionRepository transactionRepository;
    private final CircuitBreakerService circuitBreakerService;

    public GatewayOrchestrationService(
            GatewayClientRegistry gatewayClientRegistry,
            TransactionStateMachineService transactionStateMachineService,
            TransactionRepository transactionRepository,
            CircuitBreakerService circuitBreakerService) {
        this.gatewayClientRegistry = gatewayClientRegistry;
        this.transactionStateMachineService = transactionStateMachineService;
        this.transactionRepository = transactionRepository;
        this.circuitBreakerService = circuitBreakerService;
    }

    @Transactional
    public Transaction authorizePayment(Transaction transaction, GatewayResponse selectedGateway) {
        return authorizePayment(transaction, selectedGateway, true);
    }

    @Transactional
    public Transaction authorizePayment(
            Transaction transaction,
            GatewayResponse selectedGateway,
            boolean finalAttempt) {
        transaction.setGateway(selectedGateway.getGatewayName());
        transactionRepository.save(transaction);

        if (transaction.getStatus() != TransactionStatus.PROCESSING) {
            transactionStateMachineService.transition(
                    transaction,
                    TransactionStatus.PROCESSING,
                    "Routed to " + selectedGateway.getGatewayName() + ": " + selectedGateway.getRoutingReason());
        }

        if (!circuitBreakerService.isCallPermitted(selectedGateway.getGatewayName(), transaction.getPaymentMethod())) {
            throw new GatewayProcessingException(
                    "Circuit breaker open for gateway " + selectedGateway.getGatewayName(),
                    transaction.getTraceId(),
                    selectedGateway.getGatewayName());
        }

        GatewayClient gatewayClient = gatewayClientRegistry.getClient(selectedGateway.getGatewayName());
        GatewayPaymentRequest request = GatewayPaymentRequest.builder()
                .traceId(transaction.getTraceId())
                .merchantOrderId(transaction.getMerchantOrderId())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .paymentMethod(transaction.getPaymentMethod())
                .gatewayName(selectedGateway.getGatewayName())
                .build();

        long startedAt = System.currentTimeMillis();
        try {
            GatewayPaymentResponse response = gatewayClient.authorizePayment(request);
            long latencyMs = System.currentTimeMillis() - startedAt;

            if (response.getStatus() == GatewayResultStatus.SUCCESS) {
                circuitBreakerService.recordSuccess(
                        selectedGateway.getGatewayName(),
                        transaction.getPaymentMethod(),
                        latencyMs,
                        transaction.getTraceId());
                return handleAuthorizeResponse(transaction, response, finalAttempt);
            }

            circuitBreakerService.recordFailure(
                    selectedGateway.getGatewayName(),
                    transaction.getPaymentMethod(),
                    latencyMs,
                    response.getMessage(),
                    transaction.getTraceId());
            return handleAuthorizeFailure(transaction, response.getMessage(), selectedGateway.getGatewayName(), finalAttempt);
        } catch (GatewayException ex) {
            long latencyMs = System.currentTimeMillis() - startedAt;
            circuitBreakerService.recordFailure(
                    selectedGateway.getGatewayName(),
                    transaction.getPaymentMethod(),
                    latencyMs,
                    ex.getMessage(),
                    transaction.getTraceId());

            log.error("[traceId={}] Authorization failed via {}: {}",
                    transaction.getTraceId(), selectedGateway.getGatewayName(), ex.getMessage());

            if (finalAttempt && transaction.getStatus() != TransactionStatus.FAILED) {
                transactionStateMachineService.transition(
                        transaction,
                        TransactionStatus.FAILED,
                        "Authorization failed: " + ex.getMessage());
            }
            throw ex;
        }
    }

    @Transactional
    public Transaction capturePayment(Transaction transaction) {
        GatewayClient gatewayClient = gatewayClientRegistry.getClient(transaction.getGateway());
        GatewayCaptureRequest request = GatewayCaptureRequest.builder()
                .traceId(transaction.getTraceId())
                .merchantOrderId(transaction.getMerchantOrderId())
                .gatewayReferenceId(transaction.getGatewayReferenceId())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .gatewayName(transaction.getGateway())
                .build();

        long startedAt = System.currentTimeMillis();
        try {
            GatewayCaptureResponse response = gatewayClient.capturePayment(request);
            long latencyMs = System.currentTimeMillis() - startedAt;

            if (response.getStatus() == GatewayResultStatus.SUCCESS) {
                circuitBreakerService.recordSuccess(
                        transaction.getGateway(),
                        transaction.getPaymentMethod(),
                        latencyMs,
                        transaction.getTraceId());
                transactionStateMachineService.transition(
                        transaction, TransactionStatus.CAPTURED, "Payment captured at " + transaction.getGateway());
                transactionStateMachineService.transition(
                        transaction, TransactionStatus.SETTLED, "Payment settled at " + transaction.getGateway());
                return transactionRepository.findById(transaction.getId()).orElse(transaction);
            }

            circuitBreakerService.recordFailure(
                    transaction.getGateway(),
                    transaction.getPaymentMethod(),
                    latencyMs,
                    response.getMessage(),
                    transaction.getTraceId());
            transactionStateMachineService.transition(
                    transaction, TransactionStatus.FAILED, "Capture failed: " + response.getMessage());
            throw new GatewayProcessingException(
                    response.getMessage(), transaction.getTraceId(), transaction.getGateway());
        } catch (GatewayException ex) {
            long latencyMs = System.currentTimeMillis() - startedAt;
            circuitBreakerService.recordFailure(
                    transaction.getGateway(),
                    transaction.getPaymentMethod(),
                    latencyMs,
                    ex.getMessage(),
                    transaction.getTraceId());
            throw ex;
        }
    }

    @Transactional
    public Transaction refundPayment(Transaction transaction, BigDecimal amount) {
        GatewayClient gatewayClient = gatewayClientRegistry.getClient(transaction.getGateway());
        GatewayRefundRequest request = GatewayRefundRequest.builder()
                .traceId(transaction.getTraceId())
                .merchantOrderId(transaction.getMerchantOrderId())
                .gatewayReferenceId(transaction.getGatewayReferenceId())
                .amount(amount)
                .currency(transaction.getCurrency())
                .gatewayName(transaction.getGateway())
                .build();

        long startedAt = System.currentTimeMillis();
        try {
            GatewayRefundResponse response = gatewayClient.refundPayment(request);
            long latencyMs = System.currentTimeMillis() - startedAt;

            if (response.getStatus() == GatewayResultStatus.SUCCESS) {
                circuitBreakerService.recordSuccess(
                        transaction.getGateway(),
                        transaction.getPaymentMethod(),
                        latencyMs,
                        transaction.getTraceId());
                transactionStateMachineService.transition(
                        transaction, TransactionStatus.REFUNDED, "Refund processed at " + transaction.getGateway());
                return transactionRepository.findById(transaction.getId()).orElse(transaction);
            }

            circuitBreakerService.recordFailure(
                    transaction.getGateway(),
                    transaction.getPaymentMethod(),
                    latencyMs,
                    response.getMessage(),
                    transaction.getTraceId());
            throw new GatewayProcessingException(
                    response.getMessage(), transaction.getTraceId(), transaction.getGateway());
        } catch (GatewayException ex) {
            long latencyMs = System.currentTimeMillis() - startedAt;
            circuitBreakerService.recordFailure(
                    transaction.getGateway(),
                    transaction.getPaymentMethod(),
                    latencyMs,
                    ex.getMessage(),
                    transaction.getTraceId());
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public GatewayStatusResponse getPaymentStatus(Transaction transaction) {
        GatewayClient gatewayClient = gatewayClientRegistry.getClient(transaction.getGateway());
        GatewayStatusRequest request = GatewayStatusRequest.builder()
                .traceId(transaction.getTraceId())
                .merchantOrderId(transaction.getMerchantOrderId())
                .gatewayReferenceId(transaction.getGatewayReferenceId())
                .gatewayName(transaction.getGateway())
                .build();
        return gatewayClient.getPaymentStatus(request);
    }

    private Transaction handleAuthorizeResponse(
            Transaction transaction,
            GatewayPaymentResponse response,
            boolean finalAttempt) {
        transaction.setGatewayReferenceId(response.getGatewayReferenceId());
        transactionRepository.save(transaction);
        log.info("[traceId={}] Payment authorized via {} with gatewayReferenceId={}",
                transaction.getTraceId(), response.getGatewayName(), response.getGatewayReferenceId());
        return transactionStateMachineService.transition(
                transaction,
                TransactionStatus.AUTHORIZED,
                "Authorized at " + response.getGatewayName());
    }

    private Transaction handleAuthorizeFailure(
            Transaction transaction,
            String message,
            String gatewayName,
            boolean finalAttempt) {
        if (finalAttempt) {
            transactionStateMachineService.transition(
                    transaction,
                    TransactionStatus.FAILED,
                    "Authorization declined: " + message);
        }
        throw new GatewayProcessingException(message, transaction.getTraceId(), gatewayName);
    }
}
