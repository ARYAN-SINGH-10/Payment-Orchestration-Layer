package com.paymentorchestrator.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GatewayStatusRequest {

    private String traceId;
    private String merchantOrderId;
    private String gatewayReferenceId;
    private String gatewayName;
}
