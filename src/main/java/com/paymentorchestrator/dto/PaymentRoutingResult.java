package com.paymentorchestrator.dto;

import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRoutingResult {

    private GatewayResponse selectedGateway;
    private Transaction transaction;
    private TransactionStatus finalStatus;
    private String gatewayReferenceId;
}
