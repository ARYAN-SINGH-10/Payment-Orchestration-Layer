package com.paymentorchestrator.idempotency;

import com.paymentorchestrator.config.IdempotencyProperties;
import com.paymentorchestrator.entity.IdempotencyKey;
import com.paymentorchestrator.entity.IdempotencyStatus;
import com.paymentorchestrator.exception.IdempotencyKeyMismatchException;
import com.paymentorchestrator.repository.IdempotencyKeyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private IdempotencyKeyRepository idempotencyKeyRepository;

    @Mock
    private IdempotencyProperties idempotencyProperties;

    @InjectMocks
    private IdempotencyService idempotencyService;

    @Test
    void beginCreatesProcessingRecordForNewKey() {
        when(idempotencyProperties.getTtlHours()).thenReturn(24L);
        when(idempotencyKeyRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(idempotencyKeyRepository.saveAndFlush(any(IdempotencyKey.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        IdempotencyAction action = idempotencyService.begin(
                "key-1", "CREATE_PAYMENT", "/api/v1/payments", "hash-1");

        assertEquals(IdempotencyActionType.PROCEED, action.getType());

        ArgumentCaptor<IdempotencyKey> captor = ArgumentCaptor.forClass(IdempotencyKey.class);
        verify(idempotencyKeyRepository).saveAndFlush(captor.capture());
        assertEquals(IdempotencyStatus.PROCESSING, captor.getValue().getStatus());
        assertEquals("hash-1", captor.getValue().getRequestHash());
    }

    @Test
    void beginReturnsCachedResponseForCompletedKey() {
        IdempotencyKey existing = completedRecord("key-1", "hash-1");
        when(idempotencyKeyRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        IdempotencyAction action = idempotencyService.begin(
                "key-1", "CREATE_PAYMENT", "/api/v1/payments", "hash-1");

        assertEquals(IdempotencyActionType.RETURN_CACHED, action.getType());
        assertEquals(existing, action.getExistingRecord());
    }

    @Test
    void beginReturnsConflictForProcessingKey() {
        IdempotencyKey existing = processingRecord("key-1", "hash-1");
        when(idempotencyKeyRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        IdempotencyAction action = idempotencyService.begin(
                "key-1", "CREATE_PAYMENT", "/api/v1/payments", "hash-1");

        assertEquals(IdempotencyActionType.CONFLICT, action.getType());
    }

    @Test
    void beginThrowsWhenSameKeyUsesDifferentPayload() {
        IdempotencyKey existing = completedRecord("key-1", "hash-1");
        when(idempotencyKeyRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        assertThrows(IdempotencyKeyMismatchException.class, () -> idempotencyService.begin(
                "key-1", "CREATE_PAYMENT", "/api/v1/payments", "hash-2"));
    }

    @Test
    void beginHandlesConcurrentReservationAsConflict() {
        IdempotencyKey existing = processingRecord("key-1", "hash-1");

        when(idempotencyKeyRepository.findByIdempotencyKey("key-1"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existing));
        when(idempotencyKeyRepository.saveAndFlush(any(IdempotencyKey.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        IdempotencyAction action = idempotencyService.begin(
                "key-1", "CREATE_PAYMENT", "/api/v1/payments", "hash-1");

        assertEquals(IdempotencyActionType.CONFLICT, action.getType());
    }

    @Test
    void completeMarksRecordCompleted() {
        IdempotencyKey existing = processingRecord("key-1", "hash-1");
        when(idempotencyKeyRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));
        when(idempotencyKeyRepository.save(any(IdempotencyKey.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        idempotencyService.complete("key-1", 201, "{\"id\":1}");

        assertEquals(IdempotencyStatus.COMPLETED, existing.getStatus());
        assertEquals(201, existing.getHttpStatusCode());
        assertEquals("{\"id\":1}", existing.getResponsePayload());
    }

    @Test
    void failMarksRecordFailed() {
        IdempotencyKey existing = processingRecord("key-1", "hash-1");
        when(idempotencyKeyRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));
        when(idempotencyKeyRepository.save(any(IdempotencyKey.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        idempotencyService.fail("key-1", 502, "{\"message\":\"gateway down\"}");

        assertEquals(IdempotencyStatus.FAILED, existing.getStatus());
        assertEquals(502, existing.getHttpStatusCode());
    }

    @Test
    void completeDoesNotOverwriteTerminalState() {
        IdempotencyKey existing = completedRecord("key-1", "hash-1");
        when(idempotencyKeyRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        idempotencyService.complete("key-1", 201, "{\"id\":1}");

        verify(idempotencyKeyRepository, never()).save(any(IdempotencyKey.class));
    }

    private IdempotencyKey processingRecord(String key, String hash) {
        return IdempotencyKey.builder()
                .idempotencyKey(key)
                .resourceType("CREATE_PAYMENT")
                .requestPath("/api/v1/payments")
                .requestHash(hash)
                .status(IdempotencyStatus.PROCESSING)
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }

    private IdempotencyKey completedRecord(String key, String hash) {
        return IdempotencyKey.builder()
                .idempotencyKey(key)
                .resourceType("CREATE_PAYMENT")
                .requestPath("/api/v1/payments")
                .requestHash(hash)
                .status(IdempotencyStatus.COMPLETED)
                .httpStatusCode(201)
                .responsePayload("{\"id\":1}")
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
