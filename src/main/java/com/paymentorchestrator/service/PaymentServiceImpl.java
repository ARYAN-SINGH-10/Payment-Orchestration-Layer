package com.paymentorchestrator.service;

import com.paymentorchestrator.dto.PaymentRequest;
import com.paymentorchestrator.dto.PaymentResponse;
import com.paymentorchestrator.entity.Payment;
import com.paymentorchestrator.entity.PaymentStatus;
import com.paymentorchestrator.exception.PaymentException;
import com.paymentorchestrator.gateway.PaymentGateway;
import com.paymentorchestrator.repository.PaymentRepository;
import com.paymentorchestrator.statemachine.PaymentStateMachine;
import com.paymentorchestrator.util.PaymentUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final PaymentStateMachine paymentStateMachine;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            PaymentGateway paymentGateway,
            PaymentStateMachine paymentStateMachine) {
        this.paymentRepository = paymentRepository;
        this.paymentGateway = paymentGateway;
        this.paymentStateMachine = paymentStateMachine;
    }

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        paymentGateway.process(request);

        Payment payment = new Payment();
        payment.setReferenceId(request.getReferenceId());
        payment.setAmount(request.getAmount());
        payment.setCurrency(request.getCurrency());
        payment.setStatus(PaymentStatus.PENDING);
        payment.setCreatedAt(Instant.now());
        payment.setUpdatedAt(Instant.now());

        paymentStateMachine.initialize(payment);
        Payment saved = paymentRepository.save(payment);

        return PaymentUtils.toResponse(saved);
    }

    @Override
    public PaymentResponse getPaymentByReferenceId(String referenceId) {
        Payment payment = paymentRepository.findByReferenceId(referenceId)
                .orElseThrow(() -> new PaymentException("Payment not found: " + referenceId));
        return PaymentUtils.toResponse(payment);
    }
}
