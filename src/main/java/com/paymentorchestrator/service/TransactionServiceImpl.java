package com.paymentorchestrator.service;

import com.paymentorchestrator.dto.CreateTransactionRequest;
import com.paymentorchestrator.dto.PaymentRoutingResult;
import com.paymentorchestrator.dto.RefundTransactionRequest;
import com.paymentorchestrator.dto.TransactionResponse;
import com.paymentorchestrator.dto.TransactionStatusResponse;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.exception.DuplicateTransactionException;
import com.paymentorchestrator.exception.InvalidTransactionException;
import com.paymentorchestrator.exception.TransactionNotFoundException;
import com.paymentorchestrator.gateway.GatewayOrchestrationService;
import com.paymentorchestrator.repository.TransactionRepository;
import com.paymentorchestrator.routing.PaymentRouter;
import com.paymentorchestrator.statemachine.TransactionStateMachineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class TransactionServiceImpl implements TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionServiceImpl.class);

    private final TransactionRepository transactionRepository;
    private final TransactionStateMachineService transactionStateMachineService;
    private final PaymentRouter paymentRouter;
    private final GatewayOrchestrationService gatewayOrchestrationService;

    public TransactionServiceImpl(
            TransactionRepository transactionRepository,
            TransactionStateMachineService transactionStateMachineService,
            PaymentRouter paymentRouter,
            GatewayOrchestrationService gatewayOrchestrationService) {
        this.transactionRepository = transactionRepository;
        this.transactionStateMachineService = transactionStateMachineService;
        this.paymentRouter = paymentRouter;
        this.gatewayOrchestrationService = gatewayOrchestrationService;
    }

    @Override
    @Transactional
    public TransactionResponse createTransaction(CreateTransactionRequest request) {
        validateAmount(request.getAmount());

        if (transactionRepository.existsByMerchantOrderId(request.getMerchantOrderId())) {
            throw new DuplicateTransactionException(
                    "Transaction already exists for merchantOrderId: " + request.getMerchantOrderId());
        }

        Transaction transaction = Transaction.builder()
                .merchantOrderId(request.getMerchantOrderId())
                .amount(request.getAmount())
                .currency(request.getCurrency().toUpperCase())
                .paymentMethod(request.getPaymentMethod())
                .traceId(UUID.randomUUID().toString())
                .build();

        Transaction initialized = transactionStateMachineService.initialize(transaction);
        log.info("[traceId={}] Transaction initialized in CREATED state for merchantOrderId={}",
                initialized.getTraceId(), initialized.getMerchantOrderId());

        PaymentRoutingResult routingResult = paymentRouter.routeAndAuthorize(initialized);
        return toResponse(routingResult);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionById(Long id) {
        Transaction transaction = findTransaction(id);
        return toResponse(transaction, null);
    }

    @Override
    @Transactional
    public TransactionResponse captureTransaction(Long id) {
        Transaction transaction = findTransaction(id);
        validateStatus(transaction, TransactionStatus.AUTHORIZED, "capture");
        log.info("[traceId={}] Capturing transaction id={}", transaction.getTraceId(), id);
        Transaction captured = gatewayOrchestrationService.capturePayment(transaction);
        return toResponse(captured, null);
    }

    @Override
    @Transactional
    public TransactionResponse refundTransaction(Long id, RefundTransactionRequest request) {
        validateAmount(request.getAmount());
        Transaction transaction = findTransaction(id);
        validateRefundableStatus(transaction);
        log.info("[traceId={}] Refunding transaction id={} amount={}",
                transaction.getTraceId(), id, request.getAmount());
        Transaction refunded = gatewayOrchestrationService.refundPayment(transaction, request.getAmount());
        return toResponse(refunded, null);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionStatusResponse getTransactionGatewayStatus(Long id) {
        Transaction transaction = findTransaction(id);
        if (transaction.getGateway() == null || transaction.getGatewayReferenceId() == null) {
            throw new InvalidTransactionException("Transaction has not been routed to a gateway yet");
        }
        return TransactionStatusResponse.builder()
                .transaction(toResponse(transaction, null))
                .gatewayStatus(gatewayOrchestrationService.getPaymentStatus(transaction))
                .build();
    }

    private Transaction findTransaction(Long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found with id: " + id));
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException("amount must be greater than 0");
        }
    }

    private void validateStatus(Transaction transaction, TransactionStatus expected, String operation) {
        if (transaction.getStatus() != expected) {
            throw new InvalidTransactionException(
                    "Cannot " + operation + " transaction in status " + transaction.getStatus());
        }
    }

    private void validateRefundableStatus(Transaction transaction) {
        if (transaction.getStatus() != TransactionStatus.AUTHORIZED
                && transaction.getStatus() != TransactionStatus.CAPTURED
                && transaction.getStatus() != TransactionStatus.SETTLED) {
            throw new InvalidTransactionException(
                    "Cannot refund transaction in status " + transaction.getStatus());
        }
    }

    private TransactionResponse toResponse(PaymentRoutingResult routingResult) {
        return toResponse(routingResult.getTransaction(), routingResult.getSelectedGateway().getRoutingReason());
    }

    private TransactionResponse toResponse(Transaction transaction, String routingReason) {
        return TransactionResponse.builder()
                .id(transaction.getId())
                .merchantOrderId(transaction.getMerchantOrderId())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .paymentMethod(transaction.getPaymentMethod())
                .gateway(transaction.getGateway())
                .gatewayReferenceId(transaction.getGatewayReferenceId())
                .routingReason(routingReason)
                .status(transaction.getStatus())
                .traceId(transaction.getTraceId())
                .createdAt(transaction.getCreatedAt())
                .updatedAt(transaction.getUpdatedAt())
                .build();
    }
}
