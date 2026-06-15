package com.paymentorchestrator.idempotency;

import com.paymentorchestrator.config.IdempotencyProperties;
import com.paymentorchestrator.entity.IdempotencyKey;
import com.paymentorchestrator.entity.IdempotencyStatus;
import com.paymentorchestrator.exception.IdempotencyConflictException;
import com.paymentorchestrator.exception.IdempotencyKeyMismatchException;
import com.paymentorchestrator.repository.IdempotencyKeyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);

    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final IdempotencyProperties idempotencyProperties;

    public IdempotencyService(
            IdempotencyKeyRepository idempotencyKeyRepository,
            IdempotencyProperties idempotencyProperties) {
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.idempotencyProperties = idempotencyProperties;
    }

    @Transactional
    public IdempotencyAction begin(
            String idempotencyKey,
            String resourceType,
            String requestPath,
            String requestHash) {
        return idempotencyKeyRepository.findByIdempotencyKey(idempotencyKey)
                .map(existing -> resolveExisting(existing, requestHash))
                .orElseGet(() -> createProcessingRecord(idempotencyKey, resourceType, requestPath, requestHash));
    }

    @Transactional
    public void complete(String idempotencyKey, int httpStatusCode, String responsePayload) {
        IdempotencyKey record = getRequiredRecord(idempotencyKey);
        if (record.getStatus() != IdempotencyStatus.PROCESSING) {
            return;
        }

        record.setStatus(IdempotencyStatus.COMPLETED);
        record.setHttpStatusCode(httpStatusCode);
        record.setResponsePayload(responsePayload);
        idempotencyKeyRepository.save(record);

        log.info("Idempotency key={} marked COMPLETED with httpStatus={}", idempotencyKey, httpStatusCode);
    }

    @Transactional
    public void fail(String idempotencyKey, int httpStatusCode, String responsePayload) {
        IdempotencyKey record = getRequiredRecord(idempotencyKey);
        if (record.getStatus() != IdempotencyStatus.PROCESSING) {
            return;
        }

        record.setStatus(IdempotencyStatus.FAILED);
        record.setHttpStatusCode(httpStatusCode);
        record.setResponsePayload(responsePayload);
        idempotencyKeyRepository.save(record);

        log.warn("Idempotency key={} marked FAILED with httpStatus={}", idempotencyKey, httpStatusCode);
    }

    @Transactional(readOnly = true)
    public boolean isProcessing(String idempotencyKey) {
        return idempotencyKeyRepository.findByIdempotencyKey(idempotencyKey)
                .map(record -> record.getStatus() == IdempotencyStatus.PROCESSING)
                .orElse(false);
    }

    @Transactional
    public int deleteExpiredKeys() {
        Instant cutoff = Instant.now();
        int deleted = idempotencyKeyRepository.deleteByExpiresAtBefore(cutoff);
        log.info("Deleted {} expired idempotency keys", deleted);
        return deleted;
    }

    private IdempotencyAction resolveExisting(IdempotencyKey existing, String requestHash) {
        if (!existing.getRequestHash().equals(requestHash)) {
            throw new IdempotencyKeyMismatchException(
                    "Idempotency-Key reused with a different request payload");
        }

        return switch (existing.getStatus()) {
            case COMPLETED, FAILED -> IdempotencyAction.returnCached(existing);
            case PROCESSING -> IdempotencyAction.conflict(existing);
        };
    }

    private IdempotencyAction createProcessingRecord(
            String idempotencyKey,
            String resourceType,
            String requestPath,
            String requestHash) {
        Instant now = Instant.now();
        IdempotencyKey record = IdempotencyKey.builder()
                .idempotencyKey(idempotencyKey)
                .resourceType(resourceType)
                .requestPath(requestPath)
                .requestHash(requestHash)
                .status(IdempotencyStatus.PROCESSING)
                .createdAt(now)
                .expiresAt(now.plus(idempotencyProperties.getTtlHours(), ChronoUnit.HOURS))
                .build();

        try {
            idempotencyKeyRepository.saveAndFlush(record);
            log.info("Reserved idempotency key={} for resourceType={} path={}",
                    idempotencyKey, resourceType, requestPath);
            return IdempotencyAction.proceed();
        } catch (DataIntegrityViolationException ex) {
            log.warn("Concurrent idempotency reservation detected for key={}", idempotencyKey);
            IdempotencyKey existing = idempotencyKeyRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> new IdempotencyConflictException(
                            "Concurrent request detected for Idempotency-Key: " + idempotencyKey));
            return resolveExisting(existing, requestHash);
        }
    }

    private IdempotencyKey getRequiredRecord(String idempotencyKey) {
        return idempotencyKeyRepository.findByIdempotencyKey(idempotencyKey)
                .orElseThrow(() -> new IllegalStateException(
                        "Idempotency record not found for key: " + idempotencyKey));
    }
}
