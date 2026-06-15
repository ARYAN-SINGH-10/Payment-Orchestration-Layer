package com.paymentorchestrator.util;

import com.paymentorchestrator.dto.PaymentResponse;
import com.paymentorchestrator.entity.Payment;

public final class PaymentUtils {

    private PaymentUtils() {
    }

    public static PaymentResponse toResponse(Payment payment) {
        PaymentResponse response = new PaymentResponse();
        response.setId(payment.getId());
        response.setReferenceId(payment.getReferenceId());
        response.setAmount(payment.getAmount());
        response.setCurrency(payment.getCurrency());
        response.setStatus(payment.getStatus());
        response.setCreatedAt(payment.getCreatedAt());
        return response;
    }
}
