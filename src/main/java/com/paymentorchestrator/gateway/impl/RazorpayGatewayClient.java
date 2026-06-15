package com.paymentorchestrator.gateway.impl;

import com.paymentorchestrator.gateway.GatewayNames;
import com.paymentorchestrator.gateway.simulation.GatewaySimulationEngine;
import com.paymentorchestrator.gateway.support.AbstractSimulatedGatewayClient;
import org.springframework.stereotype.Component;

@Component
public class RazorpayGatewayClient extends AbstractSimulatedGatewayClient {

    public RazorpayGatewayClient(GatewaySimulationEngine simulationEngine) {
        super(simulationEngine);
    }

    @Override
    public String getGatewayName() {
        return GatewayNames.RAZORPAY;
    }

    @Override
    protected String getReferencePrefix() {
        return "pay";
    }
}
