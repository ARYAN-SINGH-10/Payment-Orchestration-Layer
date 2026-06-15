# Testing Guide

The Payment Orchestration Layer is built with reliability in mind, backed by a comprehensive suite of 74+ automated tests covering both standard execution paths and complex failure scenarios.

## Running Tests

To run the entire test suite:
```bash
mvn clean test
```

To run a specific test class:
```bash
mvn test -Dtest=CircuitBreakerFailureTest
```

## Failure Scenario Testing

One of the most critical aspects of the Payment Orchestration Layer is how it behaves when upstream dependencies fail. We have specific tests dedicated to these scenarios.

### Circuit Breaker State Machine (`CircuitBreakerFailureTest.java`)
This pure unit test validates the `GatewayCircuitBreaker` class transitions correctly:
1. **Initial state is CLOSED**: New breaker starts healthy.
2. **Single failure stays CLOSED**: Failures below the threshold do not open the breaker.
3. **Opens after threshold**: `N` consecutive failures transition the state to `OPEN`.
4. **Success resets counter**: A successful call resets the consecutive failure counter to 0.
5. **OPEN → HALF_OPEN after timeout**: After the recovery timeout period, the state transitions to `HALF_OPEN` to probe the upstream service.
6. **HALF_OPEN success → CLOSED**: A successful probe heals the breaker and transitions back to `CLOSED`.
7. **HALF_OPEN failure → OPEN**: A failed probe immediately re-opens the breaker.
8. **Multiple cycles don't corrupt state**: Ensures idempotency of state transitions under load.

### Webhook Dead Letter Queue (`WebhookFailureTest.java`)
This integration test validates that failing webhooks are not lost.
1. A webhook with an invalid payload or throwing a processing error is received.
2. The `WebhookProcessor` retries the event up to the configured `maxRetries` with exponential backoff.
3. Once retries are exhausted, the event is moved from `webhook_queue` to `dead_letter_queue`.
4. The test asserts the event exists in the DLQ with the correct `originalQueueId` and `lastError`.

## Adding New Tests

When adding new features, please adhere to the following testing guidelines:

1. **Gateways**: Do not make real HTTP calls in tests. Use `@MockBean` for `GatewayClient` interfaces or rely on the `GatewaySimulationEngine` configured in `application-test.properties`.
2. **State Machine**: Any new transition in `TransactionStateMachineService` must have an accompanying unit test in `TransactionStateMachineServiceTest` to prevent invalid state transitions (e.g., `REFUNDED` to `CAPTURED`).
3. **Database**: Use `@DataJpaTest` for repository testing. For integration tests requiring the database, Spring Boot will automatically configure an in-memory H2 database or clean up the MySQL database between tests (if configured properly). Ensure you clean up entities after tests to prevent state bleeding (e.g., `transactionRepository.deleteAll()`).
