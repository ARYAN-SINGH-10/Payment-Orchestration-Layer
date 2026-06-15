package com.paymentorchestrator.idempotency;

import com.paymentorchestrator.entity.IdempotencyKey;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class IdempotencyAction {

    IdempotencyActionType type;
    IdempotencyKey existingRecord;

    public static IdempotencyAction proceed() {
        return IdempotencyAction.builder().type(IdempotencyActionType.PROCEED).build();
    }

    public static IdempotencyAction returnCached(IdempotencyKey record) {
        return IdempotencyAction.builder()
                .type(IdempotencyActionType.RETURN_CACHED)
                .existingRecord(record)
                .build();
    }

    public static IdempotencyAction conflict(IdempotencyKey record) {
        return IdempotencyAction.builder()
                .type(IdempotencyActionType.CONFLICT)
                .existingRecord(record)
                .build();
    }
}
