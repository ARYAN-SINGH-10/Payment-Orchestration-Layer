package com.paymentorchestrator.statemachine;

public enum PaymentState {
    INITIATED,
    AUTHORIZED,
    CAPTURED,
    SETTLED,
    DECLINED
}
