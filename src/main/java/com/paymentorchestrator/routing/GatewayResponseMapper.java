package com.paymentorchestrator.routing;

import com.paymentorchestrator.dto.GatewayResponse;

public final class GatewayResponseMapper {

    private GatewayResponseMapper() {
    }

    public static GatewayResponse toResponse(
            GatewayCandidate candidate,
            RoutingStrategyType strategy,
            String routingReason) {
        return GatewayResponse.builder()
                .gatewayRouteId(candidate.getRouteId())
                .gatewayName(candidate.getGatewayName())
                .provider(candidate.getProvider())
                .strategy(strategy)
                .routingReason(routingReason)
                .healthScore(candidate.getHealthScore())
                .healthStatus(candidate.getHealthStatus())
                .latencyMs(candidate.getLatencyMs())
                .successRate(candidate.getSuccessRate())
                .build();
    }
}
