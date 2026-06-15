package com.paymentorchestrator.entity;

public enum TransactionStatus {
    CREATED,
    PROCESSING,
    AUTHORIZED,
    CAPTURED,
    SETTLED,
    FAILED,
    REFUNDED
}
