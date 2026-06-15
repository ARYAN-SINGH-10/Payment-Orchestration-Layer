package com.paymentorchestrator.circuitbreaker;

import java.util.Locale;

public record CircuitBreakerKey(String gatewayName, String paymentMethod) {

    public static CircuitBreakerKey of(String gatewayName, String paymentMethod) {
        return new CircuitBreakerKey(
                normalize(gatewayName),
                normalize(paymentMethod));
    }

    public String value() {
        return gatewayName + ":" + paymentMethod;
    }

    private static String normalize(String value) {
        return value == null ? "UNKNOWN" : value.trim().toUpperCase(Locale.ROOT);
    }
}
