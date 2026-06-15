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
public class GatewayPaymentRequest {

    private String traceId;
    private String merchantOrderId;
    private BigDecimal amount;
    private String currency;
    private String paymentMethod;
    private String gatewayName;
}
