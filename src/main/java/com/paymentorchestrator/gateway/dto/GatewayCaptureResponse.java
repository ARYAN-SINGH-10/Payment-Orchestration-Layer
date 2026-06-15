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
public class GatewayCaptureResponse {

    private String gatewayReferenceId;
    private GatewayResultStatus status;
    private String message;
    private String traceId;
    private String gatewayName;
    private BigDecimal capturedAmount;
    private String currency;
}
