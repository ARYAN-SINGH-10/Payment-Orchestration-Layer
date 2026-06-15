package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.DeadLetterQueue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DeadLetterQueueRepository extends JpaRepository<DeadLetterQueue, Long> {

    Optional<DeadLetterQueue> findByEventId(String eventId);
}
