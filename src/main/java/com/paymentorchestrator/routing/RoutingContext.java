package com.paymentorchestrator.routing;

import lombok.Builder;
import lombok.Singular;
import lombok.Value;

import java.util.Comparator;
import java.util.List;

@Value
@Builder
public class RoutingContext {

    String paymentMethod;

    @Singular("candidate")
    List<GatewayCandidate> candidates;

    public List<GatewayCandidate> getEligibleCandidates() {
        return candidates.stream()
                .filter(GatewayCandidate::isEligible)
                .toList();
    }

    public List<GatewayCandidate> getFailoverOrderedCandidates() {
        return getEligibleCandidates().stream()
                .sorted(Comparator.comparingInt(GatewayCandidate::getPriority))
                .toList();
    }
}
