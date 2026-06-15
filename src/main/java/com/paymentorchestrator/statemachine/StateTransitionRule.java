package com.paymentorchestrator.statemachine;

import com.paymentorchestrator.entity.TransactionStatus;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

public final class StateTransitionRule {

    private static final Map<TransactionStatus, Set<TransactionStatus>> ALLOWED_TRANSITIONS;

    static {
        Map<TransactionStatus, Set<TransactionStatus>> transitions = new EnumMap<>(TransactionStatus.class);

        transitions.put(TransactionStatus.CREATED, Set.of(
                TransactionStatus.PROCESSING,
                TransactionStatus.FAILED));

        transitions.put(TransactionStatus.PROCESSING, Set.of(
                TransactionStatus.AUTHORIZED,
                TransactionStatus.FAILED));

        transitions.put(TransactionStatus.AUTHORIZED, Set.of(
                TransactionStatus.CAPTURED,
                TransactionStatus.FAILED,
                TransactionStatus.REFUNDED));

        transitions.put(TransactionStatus.CAPTURED, Set.of(
                TransactionStatus.SETTLED,
                TransactionStatus.FAILED,
                TransactionStatus.REFUNDED));

        transitions.put(TransactionStatus.SETTLED, Set.of(
                TransactionStatus.REFUNDED));

        transitions.put(TransactionStatus.FAILED, Set.of());
        transitions.put(TransactionStatus.REFUNDED, Set.of());

        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(transitions);
    }

    private final TransactionStatus from;
    private final TransactionStatus to;

    private StateTransitionRule(TransactionStatus from, TransactionStatus to) {
        this.from = from;
        this.to = to;
    }

    public static StateTransitionRule of(TransactionStatus from, TransactionStatus to) {
        return new StateTransitionRule(from, to);
    }

    public static boolean isAllowed(TransactionStatus from, TransactionStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS
                .getOrDefault(from, Set.of())
                .contains(to);
    }

    public static Set<TransactionStatus> getAllowedTargetStates(TransactionStatus from) {
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of());
    }

    public TransactionStatus getFrom() {
        return from;
    }

    public TransactionStatus getTo() {
        return to;
    }
}
