package com.paymentorchestrator.dto;

import com.paymentorchestrator.gateway.dto.GatewayStatusResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionStatusResponse {

    private TransactionResponse transaction;
    private GatewayStatusResponse gatewayStatus;
}
