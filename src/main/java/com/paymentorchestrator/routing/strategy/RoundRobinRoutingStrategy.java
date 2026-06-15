package com.paymentorchestrator.routing.strategy;

import com.paymentorchestrator.dto.GatewayResponse;
import com.paymentorchestrator.exception.NoAvailableGatewayException;
import com.paymentorchestrator.routing.GatewayCandidate;
import com.paymentorchestrator.routing.GatewayResponseMapper;
import com.paymentorchestrator.routing.RoundRobinIndexProvider;
import com.paymentorchestrator.routing.RoutingContext;
import com.paymentorchestrator.routing.RoutingStrategy;
import com.paymentorchestrator.routing.RoutingStrategyType;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class RoundRobinRoutingStrategy implements RoutingStrategy {

    private final RoundRobinIndexProvider indexProvider;

    public RoundRobinRoutingStrategy(RoundRobinIndexProvider indexProvider) {
        this.indexProvider = indexProvider;
    }

    @Override
    public RoutingStrategyType getType() {
        return RoutingStrategyType.ROUND_ROBIN;
    }

    @Override
    public GatewayResponse select(RoutingContext context) {
        List<GatewayCandidate> eligible = context.getEligibleCandidates().stream()
                .sorted(Comparator.comparingInt(GatewayCandidate::getPriority))
                .toList();

        if (eligible.isEmpty()) {
            throw new NoAvailableGatewayException("No healthy gateway available for round-robin routing");
        }

        int index = indexProvider.nextIndex(eligible.size());
        GatewayCandidate selected = eligible.get(index);

        String reason = String.format(
                "Selected gateway '%s' via round-robin at index %d of %d eligible gateways",
                selected.getGatewayName(),
                index,
                eligible.size());

        return GatewayResponseMapper.toResponse(selected, getType(), reason);
    }
}
