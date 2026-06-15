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
public class FailoverRoutingStrategy implements RoutingStrategy {

    @Override
    public RoutingStrategyType getType() {
        return RoutingStrategyType.FAILOVER;
    }

    @Override
    public GatewayResponse select(RoutingContext context) {
        List<GatewayCandidate> eligible = context.getEligibleCandidates().stream()
                .sorted(Comparator.comparingInt(GatewayCandidate::getPriority))
                .toList();

        if (eligible.isEmpty()) {
            throw new NoAvailableGatewayException("No healthy gateway available for failover routing");
        }

        GatewayCandidate selected = eligible.get(0);
        String reason = String.format(
                "Selected primary failover gateway '%s' with priority %d and status %s",
                selected.getGatewayName(),
                selected.getPriority(),
                selected.getHealthStatus());

        return GatewayResponseMapper.toResponse(selected, getType(), reason);
    }
}
