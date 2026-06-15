package com.paymentorchestrator.dto;

import com.paymentorchestrator.entity.GatewayHealthStatus;
import com.paymentorchestrator.routing.RoutingStrategyType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GatewayResponse {

    private Long gatewayRouteId;
    private String gatewayName;
    private String provider;
    private RoutingStrategyType strategy;
    private String routingReason;
    private double healthScore;
    private GatewayHealthStatus healthStatus;
    private Long latencyMs;
    private BigDecimal successRate;
}
