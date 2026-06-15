package com.paymentorchestrator.idempotency;

public final class IdempotencyConstants {

    public static final String HEADER_NAME = "Idempotency-Key";
    public static final String CREATE_PAYMENT_RESOURCE = "CREATE_PAYMENT";
    public static final String CACHED_BODY_REQUEST_ATTR = "idempotency.cachedBodyRequest";

    private IdempotencyConstants() {
    }
}
