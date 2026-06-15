package com.paymentorchestrator.gateway.simulation;

import com.paymentorchestrator.config.GatewayProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class GatewaySimulationEngine {

    private static final BigDecimal FAILURE_TRIGGER = new BigDecimal("0.99");
    private static final BigDecimal TIMEOUT_TRIGGER = new BigDecimal("0.98");
    private static final BigDecimal UNAVAILABLE_TRIGGER = new BigDecimal("0.97");

    private final GatewayProperties gatewayProperties;

    public GatewaySimulationEngine(GatewayProperties gatewayProperties) {
        this.gatewayProperties = gatewayProperties;
    }

    public GatewaySimulationOutcome resolveOutcome(BigDecimal amount, String merchantOrderId) {
        if (!gatewayProperties.isSimulationEnabled()) {
            return GatewaySimulationOutcome.SUCCESS;
        }

        BigDecimal fractional = amount.remainder(BigDecimal.ONE).setScale(2, RoundingMode.HALF_UP);
        if (fractional.compareTo(FAILURE_TRIGGER) == 0) {
            return GatewaySimulationOutcome.FAILURE;
        }
        if (fractional.compareTo(TIMEOUT_TRIGGER) == 0) {
            return GatewaySimulationOutcome.TIMEOUT;
        }
        if (fractional.compareTo(UNAVAILABLE_TRIGGER) == 0) {
            return GatewaySimulationOutcome.UNAVAILABLE;
        }
        if (merchantOrderId != null && merchantOrderId.toUpperCase().endsWith("-FAIL")) {
            return GatewaySimulationOutcome.FAILURE;
        }
        if (merchantOrderId != null && merchantOrderId.toUpperCase().endsWith("-TIMEOUT")) {
            return GatewaySimulationOutcome.TIMEOUT;
        }
        if (merchantOrderId != null && merchantOrderId.toUpperCase().endsWith("-DOWN")) {
            return GatewaySimulationOutcome.UNAVAILABLE;
        }

        return GatewaySimulationOutcome.SUCCESS;
    }

    public void simulateLatency() {
        if (gatewayProperties.getSimulatedLatencyMs() <= 0) {
            return;
        }
        try {
            Thread.sleep(gatewayProperties.getSimulatedLatencyMs());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
