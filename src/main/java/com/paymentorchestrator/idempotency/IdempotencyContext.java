package com.paymentorchestrator.idempotency;

public final class IdempotencyContext {

    private static final ThreadLocal<String> CURRENT_KEY = new ThreadLocal<>();

    private IdempotencyContext() {
    }

    public static void set(String idempotencyKey) {
        CURRENT_KEY.set(idempotencyKey);
    }

    public static String get() {
        return CURRENT_KEY.get();
    }

    public static void clear() {
        CURRENT_KEY.remove();
    }
}
