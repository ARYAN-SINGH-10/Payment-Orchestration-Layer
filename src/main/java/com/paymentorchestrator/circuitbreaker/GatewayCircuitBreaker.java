package com.paymentorchestrator.circuitbreaker;

import com.paymentorchestrator.config.CircuitBreakerProperties;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

public class GatewayCircuitBreaker {

    private final String gatewayName;
    private final String paymentMethod;
    private final CircuitBreakerProperties properties;

    private volatile CircuitBreakerState state = CircuitBreakerState.CLOSED;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicInteger halfOpenCalls = new AtomicInteger(0);
    private volatile Instant openedAt;
    private volatile Instant lastStateChangeAt = Instant.now();

    public GatewayCircuitBreaker(String gatewayName, String paymentMethod, CircuitBreakerProperties properties) {
        this.gatewayName = gatewayName;
        this.paymentMethod = paymentMethod;
        this.properties = properties;
    }

    public synchronized boolean isAvailableForRouting() {
        if (state == CircuitBreakerState.CLOSED || state == CircuitBreakerState.HALF_OPEN) {
            return true;
        }
        return openedAt != null
                && Instant.now().isAfter(openedAt.plusMillis(properties.getRecoveryTimeoutMs()));
    }

    public synchronized boolean allowRequest() {
        Instant now = Instant.now();

        if (state == CircuitBreakerState.CLOSED) {
            return true;
        }

        if (state == CircuitBreakerState.OPEN) {
            if (openedAt != null
                    && now.isAfter(openedAt.plusMillis(properties.getRecoveryTimeoutMs()))) {
                transitionTo(CircuitBreakerState.HALF_OPEN);
                halfOpenCalls.set(0);
                return true;
            }
            return false;
        }

        return halfOpenCalls.get() < properties.getHalfOpenMaxCalls();
    }

    public synchronized void recordSuccess() {
        if (state == CircuitBreakerState.HALF_OPEN) {
            transitionTo(CircuitBreakerState.CLOSED);
        }
        consecutiveFailures.set(0);
        halfOpenCalls.set(0);
    }

    public synchronized void recordFailure() {
        consecutiveFailures.incrementAndGet();

        if (state == CircuitBreakerState.HALF_OPEN) {
            transitionTo(CircuitBreakerState.OPEN);
            openedAt = Instant.now();
            halfOpenCalls.set(0);
            return;
        }

        if (state == CircuitBreakerState.CLOSED
                && consecutiveFailures.get() >= properties.getFailureThreshold()) {
            transitionTo(CircuitBreakerState.OPEN);
            openedAt = Instant.now();
        }
    }

    public synchronized void onHalfOpenCallStarted() {
        if (state == CircuitBreakerState.HALF_OPEN) {
            halfOpenCalls.incrementAndGet();
        }
    }

    public CircuitBreakerState getState() {
        return state;
    }

    public String getGatewayName() {
        return gatewayName;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    public Instant getLastStateChangeAt() {
        return lastStateChangeAt;
    }

    public String getKey() {
        return CircuitBreakerKey.of(gatewayName, paymentMethod).value();
    }

    private void transitionTo(CircuitBreakerState newState) {
        this.state = newState;
        this.lastStateChangeAt = Instant.now();
    }
}
