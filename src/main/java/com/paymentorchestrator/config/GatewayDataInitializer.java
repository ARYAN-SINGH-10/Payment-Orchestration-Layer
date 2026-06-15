package com.paymentorchestrator.config;

import com.paymentorchestrator.circuitbreaker.CircuitBreakerState;
import com.paymentorchestrator.entity.GatewayHealthMetric;
import com.paymentorchestrator.entity.GatewayHealthStatus;
import com.paymentorchestrator.entity.GatewayRoute;
import com.paymentorchestrator.gateway.GatewayNames;
import com.paymentorchestrator.repository.GatewayHealthMetricRepository;
import com.paymentorchestrator.repository.GatewayRouteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Component
public class GatewayDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(GatewayDataInitializer.class);
    private static final String DEFAULT_PAYMENT_METHOD = "CARD";

    private final GatewayRouteRepository gatewayRouteRepository;
    private final GatewayHealthMetricRepository gatewayHealthMetricRepository;

    public GatewayDataInitializer(
            GatewayRouteRepository gatewayRouteRepository,
            GatewayHealthMetricRepository gatewayHealthMetricRepository) {
        this.gatewayRouteRepository = gatewayRouteRepository;
        this.gatewayHealthMetricRepository = gatewayHealthMetricRepository;
    }

    @Override
    public void run(String... args) {
        if (gatewayRouteRepository.count() > 0) {
            return;
        }

        log.info("Seeding default gateway routes");
        List<GatewaySeed> seeds = List.of(
                new GatewaySeed(GatewayNames.RAZORPAY, "Razorpay", 1, 95, 120L),
                new GatewaySeed(GatewayNames.STRIPE, "Stripe", 2, 98, 80L),
                new GatewaySeed(GatewayNames.PAYU, "PayU", 3, 92, 150L),
                new GatewaySeed(GatewayNames.UPI, "NPCI UPI", 4, 99, 60L));

        Instant now = Instant.now();
        for (GatewaySeed seed : seeds) {
            GatewayRoute route = new GatewayRoute();
            route.setGatewayName(seed.gatewayName());
            route.setProvider(seed.provider());
            route.setPriority(seed.priority());
            route.setActive(true);
            route.setCreatedAt(now);
            GatewayRoute savedRoute = gatewayRouteRepository.save(route);

            GatewayHealthMetric metric = GatewayHealthMetric.builder()
                    .gatewayRoute(savedRoute)
                    .paymentMethod(DEFAULT_PAYMENT_METHOD)
                    .latencyMs(seed.latencyMs())
                    .successRate(BigDecimal.valueOf(seed.successRate()))
                    .successCount(100)
                    .failureCount(0)
                    .circuitBreakerState(CircuitBreakerState.CLOSED)
                    .status(GatewayHealthStatus.HEALTHY)
                    .notes("Initial seed metric")
                    .recordedAt(now)
                    .build();
            gatewayHealthMetricRepository.save(metric);
        }
    }

    private record GatewaySeed(
            String gatewayName,
            String provider,
            int priority,
            int successRate,
            long latencyMs) {
    }
}
