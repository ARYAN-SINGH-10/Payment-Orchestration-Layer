package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.ProcessedWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessedWebhookEventRepository extends JpaRepository<ProcessedWebhookEvent, Long> {

    Optional<ProcessedWebhookEvent> findByEventId(String eventId);

    List<ProcessedWebhookEvent> findByTransactionId(Long transactionId);
}
