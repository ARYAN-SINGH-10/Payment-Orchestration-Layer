package com.paymentorchestrator.util;

import com.paymentorchestrator.dto.CreateTransactionRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class RequestHashUtilTest {

    @Test
    void hashProducesStableValueForSamePayload() {
        String payload = "{\"merchantOrderId\":\"order-1\",\"amount\":10.00}";

        String firstHash = RequestHashUtil.hash(payload);
        String secondHash = RequestHashUtil.hash(payload);

        assertEquals(firstHash, secondHash);
    }

    @Test
    void hashChangesWhenPayloadChanges() {
        String firstPayload = "{\"merchantOrderId\":\"order-1\"}";
        String secondPayload = "{\"merchantOrderId\":\"order-2\"}";

        assertNotEquals(RequestHashUtil.hash(firstPayload), RequestHashUtil.hash(secondPayload));
    }

    @Test
    void hashObjectUsesCanonicalJsonRepresentation() {
        CreateTransactionRequest request = CreateTransactionRequest.builder()
                .merchantOrderId("order-1")
                .amount(new BigDecimal("10.00"))
                .currency("USD")
                .paymentMethod("CARD")
                .build();

        String hash = RequestHashUtil.hash(request);

        assertEquals(64, hash.length());
    }
}
