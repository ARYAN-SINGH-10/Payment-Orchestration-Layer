package com.paymentorchestrator.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GatewayStatusResponse {

    private String gatewayReferenceId;
    private GatewayResultStatus status;
    private String message;
    private String traceId;
    private String gatewayName;
    private String paymentStatus;
    private BigDecimal amount;
    private String currency;
}
