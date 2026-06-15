package com.paymentorchestrator.service;

import com.paymentorchestrator.circuitbreaker.CircuitBreakerState;
import com.paymentorchestrator.entity.GatewayHealthMetric;
import com.paymentorchestrator.entity.GatewayHealthStatus;
import com.paymentorchestrator.entity.GatewayRoute;
import com.paymentorchestrator.repository.GatewayHealthMetricRepository;
import com.paymentorchestrator.repository.GatewayRouteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;

@Service
public class GatewayHealthMetricService {

    private static final Logger log = LoggerFactory.getLogger(GatewayHealthMetricService.class);

    private final GatewayRouteRepository gatewayRouteRepository;
    private final GatewayHealthMetricRepository gatewayHealthMetricRepository;

    public GatewayHealthMetricService(
            GatewayRouteRepository gatewayRouteRepository,
            GatewayHealthMetricRepository gatewayHealthMetricRepository) {
        this.gatewayRouteRepository = gatewayRouteRepository;
        this.gatewayHealthMetricRepository = gatewayHealthMetricRepository;
    }

    @Transactional
    public GatewayHealthMetric recordOutcome(
            String gatewayName,
            String paymentMethod,
            CircuitBreakerState circuitBreakerState,
            boolean success,
            long latencyMs,
            int consecutiveFailures,
            String notes) {

        GatewayRoute route = gatewayRouteRepository.findByGatewayName(gatewayName)
                .orElseThrow(() -> new IllegalArgumentException("Gateway route not found: " + gatewayName));

        GatewayHealthMetric previous = gatewayHealthMetricRepository
                .findFirstByGatewayRouteIdAndPaymentMethodOrderByRecordedAtDesc(route.getId(), paymentMethod)
                .orElse(null);

        int successCount = previous != null && previous.getSuccessCount() != null
                ? previous.getSuccessCount() : 0;
        int failureCount = previous != null && previous.getFailureCount() != null
                ? previous.getFailureCount() : 0;

        if (success) {
            successCount++;
        } else {
            failureCount++;
        }

        int total = successCount + failureCount;
        BigDecimal successRate = total == 0
                ? BigDecimal.valueOf(100)
                : BigDecimal.valueOf(successCount * 100.0 / total).setScale(2, RoundingMode.HALF_UP);

        GatewayHealthStatus status = resolveHealthStatus(circuitBreakerState, successRate);

        GatewayHealthMetric metric = GatewayHealthMetric.builder()
                .gatewayRoute(route)
                .paymentMethod(paymentMethod)
                .latencyMs(latencyMs)
                .successRate(successRate)
                .successCount(successCount)
                .failureCount(failureCount)
                .circuitBreakerState(circuitBreakerState)
                .status(status)
                .notes(notes)
                .recordedAt(Instant.now())
                .build();

        GatewayHealthMetric saved = gatewayHealthMetricRepository.save(metric);
        log.info("Recorded gateway health metric gateway={} paymentMethod={} status={} circuitBreaker={} "
                        + "successRate={} latencyMs={} notes={}",
                gatewayName, paymentMethod, status, circuitBreakerState, successRate, latencyMs, notes);
        return saved;
    }

    @Transactional(readOnly = true)
    public Optional<GatewayHealthMetric> getLatestMetric(String gatewayName, String paymentMethod) {
        return gatewayRouteRepository.findByGatewayName(gatewayName)
                .flatMap(route -> gatewayHealthMetricRepository
                        .findFirstByGatewayRouteIdAndPaymentMethodOrderByRecordedAtDesc(
                                route.getId(), paymentMethod));
    }

    private GatewayHealthStatus resolveHealthStatus(CircuitBreakerState circuitBreakerState, BigDecimal successRate) {
        if (circuitBreakerState == CircuitBreakerState.OPEN) {
            return GatewayHealthStatus.DOWN;
        }
        if (circuitBreakerState == CircuitBreakerState.HALF_OPEN) {
            return GatewayHealthStatus.DEGRADED;
        }
        if (successRate.compareTo(BigDecimal.valueOf(90)) >= 0) {
            return GatewayHealthStatus.HEALTHY;
        }
        if (successRate.compareTo(BigDecimal.valueOf(70)) >= 0) {
            return GatewayHealthStatus.DEGRADED;
        }
        return GatewayHealthStatus.DOWN;
    }
}
