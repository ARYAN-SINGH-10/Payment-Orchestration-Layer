package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.Refund;
import com.paymentorchestrator.entity.RefundStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RefundRepository extends JpaRepository<Refund, Long> {

    Optional<Refund> findByReferenceId(String referenceId);

    List<Refund> findByTransactionId(Long transactionId);

    List<Refund> findByStatus(RefundStatus status);
}
