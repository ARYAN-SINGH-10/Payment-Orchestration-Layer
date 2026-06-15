package com.paymentorchestrator.gateway;

import com.paymentorchestrator.dto.PaymentRequest;

public interface PaymentGateway {

    void process(PaymentRequest request);
}
