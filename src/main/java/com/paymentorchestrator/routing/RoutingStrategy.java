package com.paymentorchestrator.routing;

import com.paymentorchestrator.dto.GatewayResponse;

public interface RoutingStrategy {

    RoutingStrategyType getType();

    GatewayResponse select(RoutingContext context);
}
