package com.paymentorchestrator.routing;

import com.paymentorchestrator.circuitbreaker.CircuitBreakerState;
import com.paymentorchestrator.entity.GatewayHealthMetric;
import com.paymentorchestrator.entity.GatewayHealthStatus;
import com.paymentorchestrator.entity.GatewayRoute;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;

@Value
@Builder
public class GatewayCandidate {

    GatewayRoute route;
    GatewayHealthMetric latestMetric;

    public static GatewayCandidate of(GatewayRoute route, GatewayHealthMetric latestMetric) {
        return GatewayCandidate.builder()
                .route(route)
                .latestMetric(latestMetric)
                .build();
    }

    public Long getRouteId() {
        return route.getId();
    }

    public String getGatewayName() {
        return route.getGatewayName();
    }

    public String getProvider() {
        return route.getProvider();
    }

    public int getPriority() {
        return route.getPriority();
    }

    public boolean isEligible() {
        if (latestMetric != null && latestMetric.getCircuitBreakerState() == CircuitBreakerState.OPEN) {
            return false;
        }
        return latestMetric == null || latestMetric.getStatus() != GatewayHealthStatus.DOWN;
    }

    public GatewayHealthStatus getHealthStatus() {
        return latestMetric != null ? latestMetric.getStatus() : GatewayHealthStatus.DEGRADED;
    }

    public Long getLatencyMs() {
        return latestMetric != null ? latestMetric.getLatencyMs() : null;
    }

    public BigDecimal getSuccessRate() {
        return latestMetric != null ? latestMetric.getSuccessRate() : null;
    }

    public double getHealthScore() {
        if (latestMetric == null) {
            return 50.0;
        }

        double statusMultiplier = switch (latestMetric.getStatus()) {
            case HEALTHY -> 1.0;
            case DEGRADED -> 0.5;
            case DOWN -> 0.0;
        };

        double circuitMultiplier = latestMetric.getCircuitBreakerState() == CircuitBreakerState.OPEN ? 0.0
                : latestMetric.getCircuitBreakerState() == CircuitBreakerState.HALF_OPEN ? 0.5
                : 1.0;

        double successRate = latestMetric.getSuccessRate().doubleValue();
        double latencyFactor = 1000.0 / (latestMetric.getLatencyMs() + 1.0);

        return statusMultiplier * circuitMultiplier * successRate * latencyFactor;
    }

    public int getRoutingWeight() {
        return Math.max(1, 100 - route.getPriority());
    }
}
