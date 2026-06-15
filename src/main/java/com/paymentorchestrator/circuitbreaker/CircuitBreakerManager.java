package com.paymentorchestrator.circuitbreaker;

import com.paymentorchestrator.config.CircuitBreakerProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class CircuitBreakerManager {

    private static final Logger log = LoggerFactory.getLogger(CircuitBreakerManager.class);

    private final CircuitBreakerProperties properties;
    private final Map<String, GatewayCircuitBreaker> breakers = new ConcurrentHashMap<>();

    public CircuitBreakerManager(CircuitBreakerProperties properties) {
        this.properties = properties;
    }

    public GatewayCircuitBreaker getBreaker(String gatewayName, String paymentMethod) {
        CircuitBreakerKey key = CircuitBreakerKey.of(gatewayName, paymentMethod);
        return breakers.computeIfAbsent(key.value(), ignored -> {
            log.info("Creating circuit breaker for gateway={} paymentMethod={}", gatewayName, paymentMethod);
            return new GatewayCircuitBreaker(gatewayName, paymentMethod, properties);
        });
    }

    public boolean isAvailableForRouting(String gatewayName, String paymentMethod) {
        return getBreaker(gatewayName, paymentMethod).isAvailableForRouting();
    }

    public boolean isCallPermitted(String gatewayName, String paymentMethod) {
        GatewayCircuitBreaker breaker = getBreaker(gatewayName, paymentMethod);
        boolean permitted = breaker.allowRequest();
        if (!permitted) {
            log.warn("Circuit breaker OPEN for gateway={} paymentMethod={} state={}",
                    gatewayName, paymentMethod, breaker.getState());
        } else if (breaker.getState() == CircuitBreakerState.HALF_OPEN) {
            breaker.onHalfOpenCallStarted();
            log.info("Circuit breaker HALF_OPEN test call permitted for gateway={} paymentMethod={}",
                    gatewayName, paymentMethod);
        }
        return permitted;
    }

    public CircuitBreakerState getState(String gatewayName, String paymentMethod) {
        return getBreaker(gatewayName, paymentMethod).getState();
    }

    public Map<String, GatewayCircuitBreaker> getAllBreakers() {
        return Map.copyOf(breakers);
    }
}
