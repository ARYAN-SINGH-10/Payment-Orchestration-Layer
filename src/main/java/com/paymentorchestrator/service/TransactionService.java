package com.paymentorchestrator.service;

import com.paymentorchestrator.dto.CreateTransactionRequest;
import com.paymentorchestrator.dto.RefundTransactionRequest;
import com.paymentorchestrator.dto.TransactionResponse;
import com.paymentorchestrator.dto.TransactionStatusResponse;

public interface TransactionService {

    TransactionResponse createTransaction(CreateTransactionRequest request);

    TransactionResponse getTransactionById(Long id);

    TransactionResponse captureTransaction(Long id);

    TransactionResponse refundTransaction(Long id, RefundTransactionRequest request);

    TransactionStatusResponse getTransactionGatewayStatus(Long id);
}
