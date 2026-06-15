package com.paymentorchestrator.routing;

import com.paymentorchestrator.circuitbreaker.CircuitBreakerService;
import com.paymentorchestrator.circuitbreaker.CircuitBreakerState;
import com.paymentorchestrator.entity.GatewayHealthMetric;
import com.paymentorchestrator.entity.GatewayRoute;
import com.paymentorchestrator.repository.GatewayHealthMetricRepository;
import com.paymentorchestrator.repository.GatewayRouteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class GatewaySelectionService {

    private static final Logger log = LoggerFactory.getLogger(GatewaySelectionService.class);
    private static final String DEFAULT_PAYMENT_METHOD = "CARD";

    private final GatewayRouteRepository gatewayRouteRepository;
    private final GatewayHealthMetricRepository gatewayHealthMetricRepository;
    private final CircuitBreakerService circuitBreakerService;

    public GatewaySelectionService(
            GatewayRouteRepository gatewayRouteRepository,
            GatewayHealthMetricRepository gatewayHealthMetricRepository,
            CircuitBreakerService circuitBreakerService) {
        this.gatewayRouteRepository = gatewayRouteRepository;
        this.gatewayHealthMetricRepository = gatewayHealthMetricRepository;
        this.circuitBreakerService = circuitBreakerService;
    }

    @Transactional(readOnly = true)
    public RoutingContext loadRoutingContext() {
        return loadRoutingContext(DEFAULT_PAYMENT_METHOD);
    }

    @Transactional(readOnly = true)
    public RoutingContext loadRoutingContext(String paymentMethod) {
        String normalizedPaymentMethod = normalizePaymentMethod(paymentMethod);
        List<GatewayRoute> activeRoutes = gatewayRouteRepository.findByActiveTrueOrderByPriorityAsc();

        RoutingContext.RoutingContextBuilder contextBuilder = RoutingContext.builder()
                .paymentMethod(normalizedPaymentMethod);

        for (GatewayRoute route : activeRoutes) {
            if (!circuitBreakerService.isAvailableForRouting(route.getGatewayName(), normalizedPaymentMethod)) {
                log.warn("Excluding gateway={} paymentMethod={} due to circuit breaker state={}",
                        route.getGatewayName(),
                        normalizedPaymentMethod,
                        circuitBreakerService.getState(route.getGatewayName(), normalizedPaymentMethod));
                continue;
            }

            GatewayHealthMetric latestMetric = gatewayHealthMetricRepository
                    .findFirstByGatewayRouteIdAndPaymentMethodOrderByRecordedAtDesc(
                            route.getId(), normalizedPaymentMethod)
                    .or(() -> gatewayHealthMetricRepository
                            .findFirstByGatewayRouteIdOrderByRecordedAtDesc(route.getId()))
                    .orElse(null);

            GatewayCandidate candidate = GatewayCandidate.of(route, latestMetric);
            if (candidate.isEligible()) {
                contextBuilder.candidate(candidate);
            } else {
                log.warn("Excluding unhealthy gateway={} paymentMethod={} healthStatus={}",
                        route.getGatewayName(),
                        normalizedPaymentMethod,
                        candidate.getHealthStatus());
            }
        }

        return contextBuilder.build();
    }

    private String normalizePaymentMethod(String paymentMethod) {
        if (paymentMethod == null || paymentMethod.isBlank()) {
            return DEFAULT_PAYMENT_METHOD;
        }
        return paymentMethod.trim().toUpperCase(Locale.ROOT);
    }
}
