# Payment Orchestration Layer with Multi-Gateway Failover

## Overview

The Payment Orchestration Layer is a production-grade Spring Boot backend system designed to provide a unified payment processing platform across multiple payment gateways.

The platform intelligently routes transactions, handles gateway failures, prevents duplicate processing, manages asynchronous webhook events, performs automated reconciliation, and exposes operational analytics APIs.

The system acts as a middleware layer between merchant applications and payment providers such as Razorpay, Stripe, PayU, and UPI.

---

## Key Features

### Smart Routing Engine

* Health-based routing
* Weighted routing
* Round-robin routing
* Failover routing
* Dynamic gateway selection

### Multi-Gateway Support

Supported gateways:

* Razorpay
* Stripe
* PayU
* UPI

Operations supported:

* Payment Authorization
* Payment Capture
* Payment Refund
* Payment Status Tracking

### Circuit Breaker Protection

Gateway resilience using:

* CLOSED state
* OPEN state
* HALF_OPEN state

Features:

* Failure threshold detection
* Automatic recovery
* Gateway isolation
* Failover support

### Transaction State Machine

Supported transaction states:

* CREATED
* PROCESSING
* AUTHORIZED
* CAPTURED
* SETTLED
* REFUNDED
* FAILED

Features:

* Strict transition validation
* Audit logging
* Transaction timeline tracking

### Idempotency Protection

Prevents duplicate processing through:

* Idempotency-Key support
* Request hashing
* Cached responses
* Concurrent request protection

### Webhook Processing

Features:

* Signature validation
* Duplicate detection
* Retry mechanism
* Dead Letter Queue
* Audit logging

### Dead Letter Queue (DLQ)

Failed webhook events are:

* Queued
* Retried
* Moved to DLQ after max retries
* Replayable through APIs

### Reconciliation Engine

Scheduled reconciliation:

* Internal state verification
* Gateway state comparison
* Discrepancy detection
* Reconciliation reporting

### Analytics & Monitoring

Provides APIs for:

* Transaction statistics
* Gateway health metrics
* Circuit breaker states
* Reconciliation summaries
* Webhook queue monitoring

### Swagger Documentation

Interactive API documentation available via OpenAPI 3.

---

# Technology Stack

| Technology        | Version |
| ----------------- | ------- |
| Java              | 21      |
| Spring Boot       | 3.x     |
| Maven             | 3.9+    |
| MySQL             | 8+      |
| Spring Data JPA   | Latest  |
| Hibernate         | Latest  |
| Lombok            | Latest  |
| OpenAPI / Swagger | Latest  |
| JUnit 5           | Latest  |

---

# Project Structure

```text
payment-orchestration-layer
│
├── src/main/java/com/paymentorchestrator
│   ├── controller
│   ├── service
│   ├── repository
│   ├── entity
│   ├── routing
│   ├── gateway
│   ├── webhook
│   ├── reconciliation
│   ├── statemachine
│   ├── config
│   ├── exception
│   └── util
│
├── src/main/resources
│   └── application.properties
│
├── src/test/java
│
├── pom.xml
├── README.md
├── Architecture.md
├── DatabaseSchema.md
├── API_Documentation.md
└── TestingGuide.md
```

---

# Database Setup

Create database:

```sql
CREATE DATABASE payment_orchestrator_db;
```

Update:

```properties
spring.datasource.username=root
spring.datasource.password=your_password_here
```

inside:

```text
src/main/resources/application.properties
```

---

# Running the Application

## Build

```bash
mvn clean install
```

## Run

```bash
mvn spring-boot:run
```

Application starts on:

```text
http://localhost:8080
```

---

# Swagger UI

Access Swagger:

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI JSON:

```text
http://localhost:8080/v3/api-docs
```

---

# API Highlights

## Payments

```http
POST /api/v1/payments
GET /api/v1/payments/{id}
POST /api/v1/payments/{id}/capture
POST /api/v1/payments/{id}/refund
```

## Webhooks

```http
POST /api/v1/webhooks/stripe
POST /api/v1/webhooks/razorpay
POST /api/v1/webhooks/payu
POST /api/v1/webhooks/upi
```

## Reconciliation

```http
POST /api/v1/reconciliation/batch
GET /api/v1/reconciliation/discrepancies
```

## Analytics

```http
GET /api/v1/admin/dashboard
GET /api/v1/admin/gateways/health
GET /api/v1/admin/webhooks/summary
```

---

# Testing

Run all tests:

```bash
mvn test
```

Current Results:

```text
Tests Run: 74
Failures: 0
Errors: 0
BUILD SUCCESS
```

---

# Documentation

Additional documentation:

* Architecture.md
* DatabaseSchema.md
* API_Documentation.md
* TestingGuide.md

---

# Future Enhancements

* Redis-based distributed idempotency
* Kafka event streaming
* ML-driven routing optimization
* Additional gateway integrations
* Distributed tracing with OpenTelemetry
* Kubernetes deployment support

---

# Author

Aryan Singh

Artificial Intelligence & Data Science

RGPV University

Academic Project – Payment Orchestration Layer
