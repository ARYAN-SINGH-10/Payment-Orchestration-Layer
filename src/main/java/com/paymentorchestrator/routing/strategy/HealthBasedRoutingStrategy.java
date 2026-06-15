package com.paymentorchestrator.routing.strategy;

import com.paymentorchestrator.dto.GatewayResponse;
import com.paymentorchestrator.exception.NoAvailableGatewayException;
import com.paymentorchestrator.routing.GatewayCandidate;
import com.paymentorchestrator.routing.GatewayResponseMapper;
import com.paymentorchestrator.routing.RoutingContext;
import com.paymentorchestrator.routing.RoutingStrategy;
import com.paymentorchestrator.routing.RoutingStrategyType;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class HealthBasedRoutingStrategy implements RoutingStrategy {

    @Override
    public RoutingStrategyType getType() {
        return RoutingStrategyType.HEALTH_BASED;
    }

    @Override
    public GatewayResponse select(RoutingContext context) {
        List<GatewayCandidate> eligible = context.getEligibleCandidates();
        if (eligible.isEmpty()) {
            throw new NoAvailableGatewayException("No healthy gateway available for health-based routing");
        }

        GatewayCandidate selected = eligible.stream()
                .max(Comparator.comparingDouble(GatewayCandidate::getHealthScore)
                        .thenComparing(GatewayCandidate::getPriority))
                .orElseThrow();

        String reason = String.format(
                "Selected healthiest gateway '%s' with health score %.2f and status %s",
                selected.getGatewayName(),
                selected.getHealthScore(),
                selected.getHealthStatus());

        return GatewayResponseMapper.toResponse(selected, getType(), reason);
    }
}
