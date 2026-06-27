# 🚀 Payment Orchestration Layer with Multi-Gateway Failover

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.x-green)
![MySQL](https://img.shields.io/badge/MySQL-8-blue)
![Docker](https://img.shields.io/badge/Docker-Enabled-2496ED?logo=docker&logoColor=white)
![Swagger](https://img.shields.io/badge/OpenAPI-3.1-brightgreen)
![Build](https://img.shields.io/badge/Build-Passing-success)
![Tests](https://img.shields.io/badge/Tests-74_Passing-success)

## 📖 Overview

The **Payment Orchestration Layer** is a production-grade backend platform built using **Spring Boot** and **MySQL** that acts as an intelligent middleware between merchant applications and multiple payment gateways.

The system provides:

* Smart payment routing
* Gateway failover
* Circuit breaker protection
* Idempotent payment processing
* Webhook handling
* Dead Letter Queue (DLQ)
* Automated reconciliation
* Operational analytics
* OpenAPI/Swagger documentation

The platform is designed to improve payment reliability, increase authorization success rates, and simplify integration with multiple payment providers.

---

# 🏗️ Architecture Overview

```text
Merchant Application
        │
        ▼
Payment Orchestration Layer
        │
 ┌──────┼──────┬──────┐
 ▼      ▼      ▼      ▼
Stripe Razorpay PayU UPI
        │
        ▼
      MySQL
```

---

# ✨ Key Features

## 🚦 Smart Routing Engine

Supports multiple routing strategies:

* Health-Based Routing
* Weighted Routing
* Round Robin Routing
* Failover Routing

Features:

* Dynamic gateway selection
* Gateway health awareness
* Automatic failover
* Routing score calculation

---

## 💳 Multi-Gateway Payment Processing

Supported gateways:

* Razorpay
* Stripe
* PayU
* UPI

Supported operations:

* Payment Authorization
* Payment Capture
* Payment Refund
* Payment Status Retrieval

---

## ⚡ Circuit Breaker Protection

Gateway resilience implementation using:

* CLOSED
* OPEN
* HALF_OPEN

Capabilities:

* Failure threshold monitoring
* Automatic recovery
* Gateway isolation
* Retry prevention during outages

---

## 🔄 Transaction State Machine

Supported states:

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
* Transaction lifecycle tracking

---

## 🛡️ Idempotency Layer

Prevents duplicate payment processing.

Features:

* Idempotency-Key support
* Request hashing
* Response caching
* Concurrent request protection

---

## 🔔 Webhook Processing

Features:

* Signature validation
* Duplicate event detection
* Retry mechanism
* Audit logging
* State synchronization

Supported webhook providers:

* Stripe
* Razorpay
* PayU
* UPI

---

## 📥 Dead Letter Queue (DLQ)

Failed webhook events are:

* Queued
* Retried
* Moved to DLQ after retry exhaustion
* Replayable through APIs

---

## 📊 Reconciliation Engine

Automated reconciliation between:

* Internal transaction records
* Gateway transaction status

Capabilities:

* Discrepancy detection
* Scheduled reconciliation
* Reconciliation reporting

---

## 📈 Analytics & Monitoring

Provides operational APIs for:

* Transaction statistics
* Gateway health
* Circuit breaker status
* Reconciliation summaries
* Webhook monitoring

---

## 📚 Swagger / OpenAPI & Accessing the App

> **Note:** Because this is a pure backend API, there is no HTML frontend at the root URL. If you visit `/`, you will see a standard **Whitelabel Error Page (404)**. This is normal!

To interact with the application, you must access the **Swagger UI** by appending `/swagger-ui/index.html` to your base URL.

**Local Environment:**
```text
http://localhost:8080/swagger-ui/index.html
```

**Production Environment (e.g., Render):**
```text
https://your-app-name.onrender.com/swagger-ui/index.html
```

**OpenAPI JSON Data:**
```text
http://localhost:8080/v3/api-docs
```

---

# 🛠️ Technology Stack

| Technology      | Version |
| --------------- | ------- |
| Java            | 21      |
| Spring Boot     | 3.x     |
| Maven           | 3.9+    |
| MySQL           | 8+      |
| Spring Data JPA | Latest  |
| Hibernate       | Latest  |
| Lombok          | Latest  |
| Swagger/OpenAPI | Latest  |
| JUnit 5         | Latest  |

---

# 📂 Project Structure

```text
payment-orchestration-layer
│
├── src
│   ├── main
│   │   ├── java/com/paymentorchestrator
│   │   │   ├── controller
│   │   │   ├── service
│   │   │   ├── repository
│   │   │   ├── entity
│   │   │   ├── routing
│   │   │   ├── gateway
│   │   │   ├── webhook
│   │   │   ├── reconciliation
│   │   │   ├── statemachine
│   │   │   ├── config
│   │   │   ├── exception
│   │   │   └── util
│   │
│   └── resources
│       └── application.properties
│
├── src/test/java
├── pom.xml
├── README.md
├── Architecture.md
├── DatabaseSchema.md
├── API_Documentation.md
└── TestingGuide.md
```

---

# 🗄️ Database Setup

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

# ▶️ Running the Application

## Build

```bash
mvn clean install
```

## Run

```bash
mvn spring-boot:run
```

Application runs at:

```text
http://localhost:8080
```

---

# 🔍 API Highlights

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

# 🧪 Testing

Run all tests:

```bash
mvn test
```

Current status:

```text
Tests Run : 74
Failures  : 0
Errors    : 0
Build     : SUCCESS
```

---

# 📑 Additional Documentation

* Architecture.md
* DatabaseSchema.md
* API_Documentation.md
* TestingGuide.md

---

# 🚀 Future Improvements

* Redis-based distributed idempotency
* Kafka event streaming
* OpenTelemetry distributed tracing
* ML-driven routing optimization
* Additional payment gateway integrations
* Kubernetes deployment support

---

# 💻 Author

**Aryan Singh**

Artificial Intelligence & Data Science

RGPV University

Academic Project – Payment Orchestration Layer
