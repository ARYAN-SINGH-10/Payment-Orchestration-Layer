package com.paymentorchestrator.circuitbreaker;

import com.paymentorchestrator.service.GatewayHealthMetricService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CircuitBreakerService {

    private static final Logger log = LoggerFactory.getLogger(CircuitBreakerService.class);

    private final CircuitBreakerManager circuitBreakerManager;
    private final GatewayHealthMetricService gatewayHealthMetricService;

    public CircuitBreakerService(
            CircuitBreakerManager circuitBreakerManager,
            GatewayHealthMetricService gatewayHealthMetricService) {
        this.circuitBreakerManager = circuitBreakerManager;
        this.gatewayHealthMetricService = gatewayHealthMetricService;
    }

    public boolean isAvailableForRouting(String gatewayName, String paymentMethod) {
        return circuitBreakerManager.isAvailableForRouting(gatewayName, paymentMethod);
    }

    public boolean isCallPermitted(String gatewayName, String paymentMethod) {
        return circuitBreakerManager.isCallPermitted(gatewayName, paymentMethod);
    }

    public CircuitBreakerState getState(String gatewayName, String paymentMethod) {
        return circuitBreakerManager.getState(gatewayName, paymentMethod);
    }

    public void recordSuccess(String gatewayName, String paymentMethod, long latencyMs, String traceId) {
        GatewayCircuitBreaker breaker = circuitBreakerManager.getBreaker(gatewayName, paymentMethod);
        CircuitBreakerState previousState = breaker.getState();
        breaker.recordSuccess();

        log.info("[traceId={}] Circuit breaker success recorded gateway={} paymentMethod={} "
                        + "previousState={} currentState={} latencyMs={}",
                traceId, gatewayName, paymentMethod, previousState, breaker.getState(), latencyMs);

        gatewayHealthMetricService.recordOutcome(
                gatewayName,
                paymentMethod,
                breaker.getState(),
                true,
                latencyMs,
                breaker.getConsecutiveFailures(),
                "Successful gateway call");
    }

    public void recordFailure(String gatewayName, String paymentMethod, long latencyMs, String reason, String traceId) {
        GatewayCircuitBreaker breaker = circuitBreakerManager.getBreaker(gatewayName, paymentMethod);
        CircuitBreakerState previousState = breaker.getState();
        breaker.recordFailure();

        log.warn("[traceId={}] Circuit breaker failure recorded gateway={} paymentMethod={} "
                        + "previousState={} currentState={} consecutiveFailures={} reason={}",
                traceId, gatewayName, paymentMethod, previousState, breaker.getState(),
                breaker.getConsecutiveFailures(), reason);

        gatewayHealthMetricService.recordOutcome(
                gatewayName,
                paymentMethod,
                breaker.getState(),
                false,
                latencyMs,
                breaker.getConsecutiveFailures(),
                reason);
    }
}
