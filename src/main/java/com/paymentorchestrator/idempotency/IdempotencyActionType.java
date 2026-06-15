package com.paymentorchestrator.idempotency;

public enum IdempotencyActionType {
    PROCEED,
    RETURN_CACHED,
    CONFLICT
}
