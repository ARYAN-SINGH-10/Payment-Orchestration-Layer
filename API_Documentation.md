# API Documentation

The Payment Orchestration Layer provides a RESTful API for integrating payments, monitoring health, processing webhooks, and administrative reconciliation.

## Swagger / OpenAPI
When running the application locally, the complete interactive OpenAPI 3.1.0 documentation is available at:
- **Swagger UI**: `http://localhost:8080/swagger-ui/index.html`
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`

---

## Core Usage Examples

### 1. Create a Payment (Idempotent)
Routes a payment to the best available gateway and authorizes the transaction.

**Request:**
```http
POST /api/v1/payments
Content-Type: application/json
Idempotency-Key: req_12345

{
  "merchantOrderId": "ORDER-9991",
  "amount": 150.50,
  "currency": "USD",
  "paymentMethod": "CREDIT_CARD"
}
```

**Response (200 OK):**
```json
{
  "id": 1,
  "merchantOrderId": "ORDER-9991",
  "amount": 150.50,
  "currency": "USD",
  "paymentMethod": "CREDIT_CARD",
  "gateway": "STRIPE",
  "gatewayReferenceId": "ch_sim_123",
  "routingReason": "HEALTH_BASED routing selected STRIPE",
  "status": "AUTHORIZED",
  "traceId": "trc_abc123"
}
```

### 2. Capture a Payment
Captures an previously `AUTHORIZED` payment.

**Request:**
```http
POST /api/v1/payments/1/capture
```

**Response (200 OK):**
```json
{
  "id": 1,
  "status": "CAPTURED",
  ...
}
```

### 3. Check Gateway Status
Polls the upstream gateway for real-time transaction status.

**Request:**
```http
GET /api/v1/payments/1/gateway-status
```

**Response:**
```json
{
  "transaction": { ... },
  "gatewayStatus": {
    "gatewayReferenceId": "ch_sim_123",
    "status": "SUCCESS",
    "gatewayName": "STRIPE",
    "paymentStatus": "succeeded"
  }
}
```

### 4. Dashboard Snapshot (Admin)
Retrieves aggregated metrics for the frontend dashboard.

**Request:**
```http
GET /api/v1/admin/dashboard
```

**Response:**
```json
{
  "capturedAt": "2026-06-16T00:00:00Z",
  "transactionStats": {
    "total": 100,
    "byStatus": {
      "CAPTURED": 80,
      "FAILED": 20
    }
  },
  "circuitBreakerSummaries": [
    {
      "gatewayName": "STRIPE",
      "paymentMethod": "CREDIT_CARD",
      "state": "CLOSED",
      "callPermitted": true
    }
  ]
}
```
