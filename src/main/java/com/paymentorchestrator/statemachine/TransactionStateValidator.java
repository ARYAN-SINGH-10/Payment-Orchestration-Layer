package com.paymentorchestrator.statemachine;

import com.paymentorchestrator.entity.TransactionStatus;
import com.paymentorchestrator.exception.InvalidStateTransitionException;
import org.springframework.stereotype.Component;

@Component
public class TransactionStateValidator {

    public void validate(TransactionStatus from, TransactionStatus to) {
        if (!StateTransitionRule.isAllowed(from, to)) {
            throw new InvalidStateTransitionException(
                    String.format("Invalid state transition from %s to %s", from, to));
        }
    }

    public boolean canTransition(TransactionStatus from, TransactionStatus to) {
        return StateTransitionRule.isAllowed(from, to);
    }
}
