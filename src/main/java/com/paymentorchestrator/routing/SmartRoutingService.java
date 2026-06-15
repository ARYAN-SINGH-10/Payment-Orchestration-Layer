package com.paymentorchestrator.routing;

import com.paymentorchestrator.config.RoutingProperties;
import com.paymentorchestrator.dto.GatewayResponse;
import com.paymentorchestrator.exception.NoAvailableGatewayException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class SmartRoutingService {

    private static final Logger log = LoggerFactory.getLogger(SmartRoutingService.class);

    private final GatewaySelectionService gatewaySelectionService;
    private final RoutingProperties routingProperties;
    private final Map<RoutingStrategyType, RoutingStrategy> strategies;

    public SmartRoutingService(
            GatewaySelectionService gatewaySelectionService,
            RoutingProperties routingProperties,
            List<RoutingStrategy> routingStrategies) {
        this.gatewaySelectionService = gatewaySelectionService;
        this.routingProperties = routingProperties;
        this.strategies = new EnumMap<>(RoutingStrategyType.class);

        for (RoutingStrategy strategy : routingStrategies) {
            this.strategies.put(strategy.getType(), strategy);
        }
    }

    public GatewayResponse selectBestGateway() {
        return selectBestGateway("CARD");
    }

    public GatewayResponse selectBestGateway(String paymentMethod) {
        return selectBestGateway(paymentMethod, routingProperties.getDefaultStrategy());
    }

    public GatewayResponse selectBestGateway(String paymentMethod, RoutingStrategyType strategyType) {
        RoutingContext context = gatewaySelectionService.loadRoutingContext(paymentMethod);

        if (context.getEligibleCandidates().isEmpty()) {
            throw new NoAvailableGatewayException(
                    "No active and healthy gateways available for paymentMethod=" + paymentMethod);
        }

        RoutingStrategy strategy = strategies.get(strategyType);
        if (strategy == null) {
            throw new IllegalArgumentException("Unsupported routing strategy: " + strategyType);
        }

        GatewayResponse selected = strategy.select(context);
        log.info("Selected gateway={} paymentMethod={} strategy={} reason={}",
                selected.getGatewayName(), paymentMethod, strategyType, selected.getRoutingReason());
        return selected;
    }

    public List<GatewayResponse> getFailoverOrderedGateways(String paymentMethod) {
        RoutingContext context = gatewaySelectionService.loadRoutingContext(paymentMethod);
        List<GatewayCandidate> orderedCandidates = context.getFailoverOrderedCandidates();

        if (orderedCandidates.isEmpty()) {
            throw new NoAvailableGatewayException(
                    "No circuit-breaker-eligible gateways available for paymentMethod=" + paymentMethod);
        }

        List<GatewayResponse> responses = new ArrayList<>();
        for (int index = 0; index < orderedCandidates.size(); index++) {
            GatewayCandidate candidate = orderedCandidates.get(index);
            String reason = String.format(
                    "Failover candidate #%d gateway='%s' priority=%d healthStatus=%s",
                    index + 1,
                    candidate.getGatewayName(),
                    candidate.getPriority(),
                    candidate.getHealthStatus());
            responses.add(GatewayResponseMapper.toResponse(candidate, RoutingStrategyType.FAILOVER, reason));
        }

        log.info("Prepared {} failover gateway candidates for paymentMethod={}",
                responses.size(), paymentMethod);
        return responses;
    }
}
