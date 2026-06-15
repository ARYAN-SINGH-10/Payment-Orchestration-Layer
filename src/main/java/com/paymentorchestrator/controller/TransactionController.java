package com.paymentorchestrator.controller;

import com.paymentorchestrator.dto.CreateTransactionRequest;
import com.paymentorchestrator.dto.RefundTransactionRequest;
import com.paymentorchestrator.dto.TransactionResponse;
import com.paymentorchestrator.dto.TransactionStatusResponse;
import com.paymentorchestrator.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> createPayment(
            @io.swagger.v3.oas.annotations.Parameter(
                    name = "Idempotency-Key",
                    in = io.swagger.v3.oas.annotations.enums.ParameterIn.HEADER,
                    required = true,
                    description = "Unique key to prevent duplicate payment processing"
            )
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateTransactionRequest request) {
        TransactionResponse response = transactionService.createTransaction(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getPayment(@PathVariable Long id) {
        TransactionResponse response = transactionService.getTransactionById(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/capture")
    public ResponseEntity<TransactionResponse> capturePayment(@PathVariable Long id) {
        TransactionResponse response = transactionService.captureTransaction(id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/refund")
    public ResponseEntity<TransactionResponse> refundPayment(
            @PathVariable Long id,
            @Valid @RequestBody RefundTransactionRequest request) {
        TransactionResponse response = transactionService.refundTransaction(id, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/gateway-status")
    public ResponseEntity<TransactionStatusResponse> getGatewayStatus(@PathVariable Long id) {
        TransactionStatusResponse response = transactionService.getTransactionGatewayStatus(id);
        return ResponseEntity.ok(response);
    }
}
