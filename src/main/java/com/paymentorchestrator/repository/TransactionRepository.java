package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByMerchantOrderId(String merchantOrderId);

    Optional<Transaction> findByTraceId(String traceId);

    Optional<Transaction> findByGatewayReferenceId(String gatewayReferenceId);

    List<Transaction> findByStatus(TransactionStatus status);

    boolean existsByMerchantOrderId(String merchantOrderId);
}
