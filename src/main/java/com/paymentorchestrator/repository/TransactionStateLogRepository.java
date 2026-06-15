package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.TransactionStateLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionStateLogRepository extends JpaRepository<TransactionStateLog, Long> {

    List<TransactionStateLog> findByTransactionIdOrderByTransitionedAtAsc(Long transactionId);
}
