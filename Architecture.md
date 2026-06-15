# Architecture

## Architecture Overview

The Payment Orchestration Layer is designed using a layered architecture within a Spring Boot application, focusing on separation of concerns, scalability, and resilience.

### Architecture Diagram

```mermaid
graph TD
    Client[Merchant Client] --> |REST API| API[Controllers]
    
    subgraph Spring Boot Application
        API --> Filter[Idempotency Filter / Interceptor]
        Filter --> ServiceLayer[Service Layer]
        
        subgraph Service Layer
            TxService[Transaction Service]
            RoutingEngine[Smart Routing Engine]
            Orchestration[Gateway Orchestration]
            Reconciliation[Reconciliation Engine]
        end
        
        ServiceLayer --> DB_Repo[Repositories JPA]
        
        RoutingEngine --> CB[Circuit Breaker Manager]
        RoutingEngine --> Selection[Gateway Selection]
        
        Orchestration --> GatewayClients[Gateway Clients]
        
        WebhookController[Webhook API] --> WebhookProcessor[Webhook Processor / DLQ]
    end
    
    DB_Repo --> DB[(MySQL Database)]
    
    GatewayClients --> |HTTP| Stripe[Stripe]
    GatewayClients --> |HTTP| Razorpay[Razorpay]
    GatewayClients --> |HTTP| PayU[PayU]
    GatewayClients --> |HTTP| UPI[NPCI UPI]
    
    Stripe --> |Webhooks| WebhookController
    Razorpay --> |Webhooks| WebhookController
```

## Component Details

### Controllers
Handle incoming HTTP requests, validate payloads, and delegate to the Service Layer.

### Idempotency Layer
Intercepts requests with `Idempotency-Key` headers. It checks if the request has been processed previously within a TTL window. If yes, it returns the cached response; otherwise, it allows processing and caches the outcome.

### Smart Routing Engine
Evaluates available `GatewayRoute`s based on health metrics, priority, and circuit breaker states. It implements multiple strategies (Failover, Round Robin, Weighted, Health Based) to select the optimal gateway.

### Gateway Orchestration
Abstracts the specific gateway implementations. It interacts with `GatewayClient` interfaces to authorize, capture, and refund payments. It also handles exceptions and updates the transaction state machine.

### Circuit Breakers
Tracks consecutive failures for each gateway/payment-method combination. Transitions between `CLOSED` (healthy), `OPEN` (failing, block requests), and `HALF_OPEN` (probing recovery) to prevent cascading failures.

### Webhook Processor
Receives asynchronous status updates from gateways. It verifies provider signatures, queues events, and processes them with retry logic. Failed events are moved to the Dead Letter Queue (DLQ).

### Reconciliation Engine
Runs scheduled background jobs to compare internal transaction states against the actual gateway states. Logs discrepancies for manual or automated resolution.
