package com.paymentorchestrator.repository;

import com.paymentorchestrator.entity.ReconciliationLog;
import com.paymentorchestrator.entity.ReconciliationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ReconciliationLogRepository extends JpaRepository<ReconciliationLog, Long> {

    List<ReconciliationLog> findByTransactionId(Long transactionId);

    List<ReconciliationLog> findByStatus(ReconciliationStatus status);

    List<ReconciliationLog> findByTransactionIdAndStatus(Long transactionId, ReconciliationStatus status);

    long countByStatus(ReconciliationStatus status);

    @Query("SELECT r FROM ReconciliationLog r WHERE r.reconciledAt >= :since ORDER BY r.reconciledAt DESC")
    List<ReconciliationLog> findRecentLogs(@Param("since") Instant since);
}
