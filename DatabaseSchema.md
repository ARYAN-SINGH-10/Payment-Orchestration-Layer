# Database Schema

## Entity Relationship Diagram

```mermaid
erDiagram
    TRANSACTIONS ||--o{ TRANSACTION_STATE_LOGS : "logs states"
    TRANSACTIONS ||--o{ REFUNDS : "has"
    TRANSACTIONS ||--o{ RECONCILIATION_LOGS : "reconciled via"
    TRANSACTIONS ||--o{ PROCESSED_WEBHOOK_EVENTS : "receives"
    TRANSACTIONS ||--o{ IDEMPOTENCY_KEYS : "deduplicated by"

    TRANSACTIONS {
        bigint id PK
        varchar merchant_order_id UK
        decimal amount
        varchar currency
        varchar payment_method
        varchar gateway
        varchar status
        varchar trace_id UK
        varchar gateway_reference_id
        timestamp created_at
        timestamp updated_at
    }

    TRANSACTION_STATE_LOGS {
        bigint id PK
        bigint transaction_id FK
        varchar from_state
        varchar to_state
        varchar reason
        timestamp transitioned_at
    }

    REFUNDS {
        bigint id PK
        bigint transaction_id FK
        varchar reference_id
        decimal amount
        varchar currency
        varchar status
        timestamp created_at
    }

    WEBHOOK_QUEUE {
        bigint id PK
        varchar event_id
        varchar provider
        text payload
        varchar signature_header
        int retry_count
        varchar status
        timestamp next_attempt_at
        text last_error
        timestamp created_at
        timestamp updated_at
    }

    DEAD_LETTER_QUEUE {
        bigint id PK
        varchar event_id
        varchar provider
        text payload
        varchar signature_header
        timestamp failed_at
        text last_error
        bigint original_queue_id
    }

    RECONCILIATION_LOGS {
        bigint id PK
        bigint transaction_id FK
        varchar status
        decimal discrepancy_amount
        text notes
        varchar gateway_status
        timestamp reconciled_at
    }

    IDEMPOTENCY_KEYS {
        bigint id PK
        varchar idempotency_key UK
        varchar resource_type
        varchar request_path
        bigint transaction_id FK
        varchar request_hash
        varchar status
        int http_status_code
        text response_payload
        timestamp created_at
        timestamp expires_at
    }

    GATEWAY_ROUTES {
        bigint id PK
        varchar gateway_name
        varchar payment_method
        int priority
        boolean is_active
        int weight
    }

    GATEWAY_HEALTH_METRICS {
        bigint id PK
        varchar gateway_name
        varchar payment_method
        decimal success_rate
        bigint latency_ms
        int success_count
        int failure_count
        timestamp recorded_at
    }
```

## Core Tables

- `transactions`: The central entity recording payment attempts, status, amount, and the selected gateway.
- `transaction_state_logs`: An append-only audit trail of status transitions for each transaction.
- `refunds`: Tracks refund attempts against a captured transaction.
- `webhook_queue`: A queue for incoming webhooks for async processing and retry.
- `dead_letter_queue`: Webhooks that exhausted their retry limits are stored here for manual intervention.
- `idempotency_keys`: Stores the hashed request and the resulting HTTP response to serve duplicate requests.
- `gateway_routes`: Configuration table for the Smart Routing Engine to decide routing logic dynamically.
- `gateway_health_metrics`: Periodically updated metrics used by the Health Based Routing Strategy.
