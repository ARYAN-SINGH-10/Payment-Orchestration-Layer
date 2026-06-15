package com.paymentorchestrator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "circuit-breaker")
public class CircuitBreakerProperties {

    private int failureThreshold = 5;
    private long recoveryTimeoutMs = 30000;
    private int halfOpenMaxCalls = 1;

    public int getFailureThreshold() {
        return failureThreshold;
    }

    public void setFailureThreshold(int failureThreshold) {
        this.failureThreshold = failureThreshold;
    }

    public long getRecoveryTimeoutMs() {
        return recoveryTimeoutMs;
    }

    public void setRecoveryTimeoutMs(long recoveryTimeoutMs) {
        this.recoveryTimeoutMs = recoveryTimeoutMs;
    }

    public int getHalfOpenMaxCalls() {
        return halfOpenMaxCalls;
    }

    public void setHalfOpenMaxCalls(int halfOpenMaxCalls) {
        this.halfOpenMaxCalls = halfOpenMaxCalls;
    }
}
