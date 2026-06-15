package com.paymentorchestrator.dto;

import com.paymentorchestrator.entity.TransactionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionResponse {

    private Long id;
    private String merchantOrderId;
    private BigDecimal amount;
    private String currency;
    private String paymentMethod;
    private String gateway;
    private String gatewayReferenceId;
    private String routingReason;
    private TransactionStatus status;
    private String traceId;
    private Instant createdAt;
    private Instant updatedAt;
}
