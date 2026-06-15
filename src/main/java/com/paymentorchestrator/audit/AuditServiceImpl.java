package com.paymentorchestrator.audit;

import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditServiceImpl(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    public void log(String entityType, String entityId, String action) {
        AuditLog auditLog = new AuditLog();
        auditLog.setEntityType(entityType);
        auditLog.setEntityId(entityId);
        auditLog.setAction(action);
        auditLog.setTimestamp(Instant.now());
        auditLogRepository.save(auditLog);
    }
}
