package com.paymentorchestrator.statemachine;

import com.paymentorchestrator.entity.Transaction;
import com.paymentorchestrator.entity.TransactionStateLog;
import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.exception.TransactionNotFoundException;
import com.paymentorchestrator.repository.TransactionRepository;
import com.paymentorchestrator.repository.TransactionStateLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class TransactionStateMachineService {

    private final TransactionRepository transactionRepository;
    private final TransactionStateLogRepository transactionStateLogRepository;
    private final TransactionStateValidator transactionStateValidator;

    public TransactionStateMachineService(
            TransactionRepository transactionRepository,
            TransactionStateLogRepository transactionStateLogRepository,
            TransactionStateValidator transactionStateValidator) {
        this.transactionRepository = transactionRepository;
        this.transactionStateLogRepository = transactionStateLogRepository;
        this.transactionStateValidator = transactionStateValidator;
    }

    @Transactional
    public Transaction initialize(Transaction transaction) {
        transaction.setStatus(TransactionStatus.CREATED);
        Transaction saved = transactionRepository.save(transaction);
        persistStateLog(saved, TransactionStatus.CREATED, TransactionStatus.CREATED, "Transaction created");
        return saved;
    }

    @Transactional
    public Transaction transition(Long transactionId, TransactionStatus targetState, String reason) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found with id: " + transactionId));
        return transition(transaction, targetState, reason);
    }

    @Transactional
    public Transaction transition(Transaction transaction, TransactionStatus targetState, String reason) {
        TransactionStatus currentState = transaction.getStatus();
        transactionStateValidator.validate(currentState, targetState);

        transaction.setStatus(targetState);
        Transaction updated = transactionRepository.save(transaction);
        persistStateLog(updated, currentState, targetState, reason);

        return updated;
    }

    public boolean canTransition(TransactionStatus from, TransactionStatus to) {
        return transactionStateValidator.canTransition(from, to);
    }

    private void persistStateLog(
            Transaction transaction,
            TransactionStatus fromState,
            TransactionStatus toState,
            String reason) {
        TransactionStateLog stateLog = TransactionStateLog.builder()
                .transaction(transaction)
                .fromState(fromState)
                .toState(toState)
                .reason(reason)
                .transitionedAt(Instant.now())
                .build();

        transactionStateLogRepository.save(stateLog);
        transaction.getStateLogs().add(stateLog);
    }
}
