package com.paymentorchestrator.routing;

import com.paymentorchestrator.dto.GatewayResponse;
import com.paymentorchestrator.dto.PaymentRoutingResult;
import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.exception.GatewayException;
import com.paymentorchestrator.exception.NoAvailableGatewayException;
import com.paymentorchestrator.gateway.GatewayOrchestrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PaymentRouter {

    private static final Logger log = LoggerFactory.getLogger(PaymentRouter.class);

    private final SmartRoutingService smartRoutingService;
    private final GatewayOrchestrationService gatewayOrchestrationService;

    public PaymentRouter(
            SmartRoutingService smartRoutingService,
            GatewayOrchestrationService gatewayOrchestrationService) {
        this.smartRoutingService = smartRoutingService;
        this.gatewayOrchestrationService = gatewayOrchestrationService;
    }

    public PaymentRoutingResult routeAndAuthorize(Transaction transaction) {
        log.info("[traceId={}] Starting routed authorization for merchantOrderId={} paymentMethod={}",
                transaction.getTraceId(), transaction.getMerchantOrderId(), transaction.getPaymentMethod());

        List<GatewayResponse> failoverGateways =
                smartRoutingService.getFailoverOrderedGateways(transaction.getPaymentMethod());

        GatewayException lastGatewayException = null;

        for (int index = 0; index < failoverGateways.size(); index++) {
            GatewayResponse selectedGateway = failoverGateways.get(index);
            boolean finalAttempt = index == failoverGateways.size() - 1;

            log.info("[traceId={}] Attempting gateway={} attempt={}/{} reason={}",
                    transaction.getTraceId(),
                    selectedGateway.getGatewayName(),
                    index + 1,
                    failoverGateways.size(),
                    selectedGateway.getRoutingReason());

            try {
                Transaction authorizedTransaction = gatewayOrchestrationService.authorizePayment(
                        transaction, selectedGateway, finalAttempt);

                log.info("[traceId={}] Authorization succeeded via gateway={} status={}",
                        transaction.getTraceId(),
                        selectedGateway.getGatewayName(),
                        authorizedTransaction.getStatus());

                return PaymentRoutingResult.builder()
                        .selectedGateway(selectedGateway)
                        .transaction(authorizedTransaction)
                        .finalStatus(authorizedTransaction.getStatus())
                        .gatewayReferenceId(authorizedTransaction.getGatewayReferenceId())
                        .build();
            } catch (GatewayException ex) {
                lastGatewayException = ex;
                log.warn("[traceId={}] Authorization failed via gateway={} attempt={}/{} error={}",
                        transaction.getTraceId(),
                        selectedGateway.getGatewayName(),
                        index + 1,
                        failoverGateways.size(),
                        ex.getMessage());

                if (finalAttempt) {
                    break;
                }
            }
        }

        if (lastGatewayException != null) {
            throw lastGatewayException;
        }

        throw new NoAvailableGatewayException(
                "All gateways failed for paymentMethod=" + transaction.getPaymentMethod());
    }
}
