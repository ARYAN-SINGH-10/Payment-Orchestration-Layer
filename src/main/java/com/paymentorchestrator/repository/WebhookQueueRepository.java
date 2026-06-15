package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.WebhookQueue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface WebhookQueueRepository extends JpaRepository<WebhookQueue, Long> {

    Optional<WebhookQueue> findByEventId(String eventId);

    List<WebhookQueue> findByStatus(String status);

    List<WebhookQueue> findByStatusInAndNextAttemptAtLessThanEqual(List<String> statuses, Instant time);
}
