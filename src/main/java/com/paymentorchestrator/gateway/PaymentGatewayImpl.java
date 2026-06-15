package com.paymentorchestrator.gateway;

import com.paymentorchestrator.dto.GatewayResponse;
import com.paymentorchestrator.dto.PaymentRequest;
import com.paymentorchestrator.gateway.dto.GatewayPaymentRequest;
import com.paymentorchestrator.gateway.dto.GatewayPaymentResponse;
import com.paymentorchestrator.routing.SmartRoutingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PaymentGatewayImpl implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(PaymentGatewayImpl.class);

    private final SmartRoutingService smartRoutingService;
    private final GatewayClientRegistry gatewayClientRegistry;

    public PaymentGatewayImpl(
            SmartRoutingService smartRoutingService,
            GatewayClientRegistry gatewayClientRegistry) {
        this.smartRoutingService = smartRoutingService;
        this.gatewayClientRegistry = gatewayClientRegistry;
    }

    @Override
    public void process(PaymentRequest request) {
        GatewayResponse selectedGateway = smartRoutingService.selectBestGateway();
        GatewayClient gatewayClient = gatewayClientRegistry.getClient(selectedGateway.getGatewayName());

        GatewayPaymentRequest gatewayPaymentRequest = GatewayPaymentRequest.builder()
                .traceId("legacy-" + request.getReferenceId())
                .merchantOrderId(request.getReferenceId())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .paymentMethod("CARD")
                .gatewayName(selectedGateway.getGatewayName())
                .build();

        log.info("[traceId={}] Processing legacy payment via {}",
                gatewayPaymentRequest.getTraceId(), selectedGateway.getGatewayName());
        GatewayPaymentResponse response = gatewayClient.authorizePayment(gatewayPaymentRequest);
        log.info("[traceId={}] Legacy payment processed with status={}",
                gatewayPaymentRequest.getTraceId(), response.getStatus());
    }
}
