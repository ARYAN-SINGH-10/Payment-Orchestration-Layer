package com.paymentorchestrator.service;

import com.paymentorchestrator.dto.PaymentRequest;
import com.paymentorchestrator.dto.PaymentResponse;

public interface PaymentService {

    PaymentResponse createPayment(PaymentRequest request);

    PaymentResponse getPaymentByReferenceId(String referenceId);
}
