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
public class GatewayCaptureRequest {

    private String traceId;
    private String merchantOrderId;
    private String gatewayReferenceId;
    private BigDecimal amount;
    private String currency;
    private String gatewayName;
}
