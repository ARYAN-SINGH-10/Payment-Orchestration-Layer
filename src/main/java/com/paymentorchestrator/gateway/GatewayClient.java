package com.paymentorchestrator.gateway;

import com.paymentorchestrator.gateway.dto.GatewayCaptureRequest;
import com.paymentorchestrator.gateway.dto.GatewayCaptureResponse;
import com.paymentorchestrator.gateway.dto.GatewayPaymentRequest;
import com.paymentorchestrator.gateway.dto.GatewayPaymentResponse;
import com.paymentorchestrator.gateway.dto.GatewayRefundRequest;
import com.paymentorchestrator.gateway.dto.GatewayRefundResponse;
import com.paymentorchestrator.gateway.dto.GatewayStatusRequest;
import com.paymentorchestrator.gateway.dto.GatewayStatusResponse;

public interface GatewayClient {

    String getGatewayName();

    GatewayPaymentResponse authorizePayment(GatewayPaymentRequest request);

    GatewayCaptureResponse capturePayment(GatewayCaptureRequest request);

    GatewayRefundResponse refundPayment(GatewayRefundRequest request);

    GatewayStatusResponse getPaymentStatus(GatewayStatusRequest request);
}
