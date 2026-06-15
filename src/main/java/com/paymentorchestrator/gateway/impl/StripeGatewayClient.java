package com.paymentorchestrator.gateway.impl;

import com.paymentorchestrator.gateway.GatewayNames;
import com.paymentorchestrator.gateway.simulation.GatewaySimulationEngine;
import com.paymentorchestrator.gateway.support.AbstractSimulatedGatewayClient;
import org.springframework.stereotype.Component;

@Component
public class StripeGatewayClient extends AbstractSimulatedGatewayClient {

    public StripeGatewayClient(GatewaySimulationEngine simulationEngine) {
        super(simulationEngine);
    }

    @Override
    public String getGatewayName() {
        return GatewayNames.STRIPE;
    }

    @Override
    protected String getReferencePrefix() {
        return "pi";
    }
}
