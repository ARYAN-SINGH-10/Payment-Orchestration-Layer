package com.paymentorchestrator.audit;

public interface AuditService {

    void log(String entityType, String entityId, String action);
}
