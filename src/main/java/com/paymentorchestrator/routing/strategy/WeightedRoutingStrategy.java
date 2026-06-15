package com.paymentorchestrator.routing.strategy;

import com.paymentorchestrator.dto.GatewayResponse;
import com.paymentorchestrator.exception.NoAvailableGatewayException;
import com.paymentorchestrator.routing.GatewayCandidate;
import com.paymentorchestrator.routing.GatewayResponseMapper;
import com.paymentorchestrator.routing.RoutingContext;
import com.paymentorchestrator.routing.RoutingStrategy;
import com.paymentorchestrator.routing.RoutingStrategyType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

@Component
public class WeightedRoutingStrategy implements RoutingStrategy {

    private final Random random;

    public WeightedRoutingStrategy() {
        this(new Random());
    }

    public WeightedRoutingStrategy(Random random) {
        this.random = random;
    }

    @Override
    public RoutingStrategyType getType() {
        return RoutingStrategyType.WEIGHTED;
    }

    @Override
    public GatewayResponse select(RoutingContext context) {
        List<GatewayCandidate> eligible = context.getEligibleCandidates();
        if (eligible.isEmpty()) {
            throw new NoAvailableGatewayException("No healthy gateway available for weighted routing");
        }

        int totalWeight = eligible.stream()
                .mapToInt(GatewayCandidate::getRoutingWeight)
                .sum();

        int randomWeight = random.nextInt(totalWeight) + 1;
        int cumulativeWeight = 0;
        GatewayCandidate selected = eligible.get(eligible.size() - 1);

        for (GatewayCandidate candidate : eligible) {
            cumulativeWeight += candidate.getRoutingWeight();
            if (randomWeight <= cumulativeWeight) {
                selected = candidate;
                break;
            }
        }

        String reason = String.format(
                "Selected gateway '%s' via weighted routing (weight=%d, totalWeight=%d)",
                selected.getGatewayName(),
                selected.getRoutingWeight(),
                totalWeight);

        return GatewayResponseMapper.toResponse(selected, getType(), reason);
    }
}
