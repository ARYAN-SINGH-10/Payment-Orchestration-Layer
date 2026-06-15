package com.paymentorchestrator.circuitbreaker;

import com.paymentorchestrator.config.CircuitBreakerProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for GatewayCircuitBreaker failure scenarios.
 * Tests the in-memory state machine transitions directly without
 * requiring Spring context or DB integration.
 */
public class CircuitBreakerFailureTest {

    private GatewayCircuitBreaker circuitBreaker;

    @BeforeEach
    void setUp() {
        CircuitBreakerProperties props = new CircuitBreakerProperties();
        props.setFailureThreshold(2);
        props.setRecoveryTimeoutMs(5000L);
        props.setHalfOpenMaxCalls(1);
        circuitBreaker = new GatewayCircuitBreaker("STRIPE", "CARD", props);
    }

    @Test
    void testInitialStateIsClosed() {
        assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
        assertTrue(circuitBreaker.isAvailableForRouting(),
                "Breaker should be available when CLOSED");
    }

    @Test
    void testSingleFailureDoesNotOpenBreaker() {
        circuitBreaker.recordFailure();
        assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState(),
                "Breaker should remain CLOSED after 1 failure when threshold=2");
        assertEquals(1, circuitBreaker.getConsecutiveFailures());
    }

    @Test
    void testCircuitBreakerOpensAfterThreshold() {
        // Failure 1 — below threshold, still CLOSED
        circuitBreaker.recordFailure();
        assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());

        // Failure 2 — hits threshold=2, transitions to OPEN
        circuitBreaker.recordFailure();
        assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState(),
                "Breaker should be OPEN after 2 consecutive failures");

        assertFalse(circuitBreaker.isAvailableForRouting(),
                "OPEN breaker should block routing");
        assertFalse(circuitBreaker.allowRequest(),
                "OPEN breaker should deny new requests");
    }

    @Test
    void testSuccessResetsConsecutiveFailures() {
        circuitBreaker.recordFailure();
        assertEquals(1, circuitBreaker.getConsecutiveFailures());

        circuitBreaker.recordSuccess();
        assertEquals(0, circuitBreaker.getConsecutiveFailures());
        assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
    }

    @Test
    void testOpenBreakerTransitionsToHalfOpenAfterTimeout() throws InterruptedException {
        CircuitBreakerProperties fastProps = new CircuitBreakerProperties();
        fastProps.setFailureThreshold(1);
        fastProps.setRecoveryTimeoutMs(50L); // 50ms timeout for fast test
        fastProps.setHalfOpenMaxCalls(1);
        GatewayCircuitBreaker fastBreaker = new GatewayCircuitBreaker("STRIPE", "CARD", fastProps);

        fastBreaker.recordFailure();
        assertEquals(CircuitBreakerState.OPEN, fastBreaker.getState());

        // Wait for recovery timeout
        Thread.sleep(100);

        // After timeout, allowRequest should transition to HALF_OPEN
        assertTrue(fastBreaker.allowRequest(), "Should allow request after recovery timeout");
        assertEquals(CircuitBreakerState.HALF_OPEN, fastBreaker.getState());
    }

    @Test
    void testHalfOpenSuccessTransitionsToClosed() throws InterruptedException {
        CircuitBreakerProperties fastProps = new CircuitBreakerProperties();
        fastProps.setFailureThreshold(1);
        fastProps.setRecoveryTimeoutMs(50L);
        fastProps.setHalfOpenMaxCalls(1);
        GatewayCircuitBreaker fastBreaker = new GatewayCircuitBreaker("STRIPE", "CARD", fastProps);

        fastBreaker.recordFailure();
        Thread.sleep(100);
        fastBreaker.allowRequest(); // Transition to HALF_OPEN

        fastBreaker.recordSuccess();
        assertEquals(CircuitBreakerState.CLOSED, fastBreaker.getState(),
                "Success in HALF_OPEN should close the breaker");
    }

    @Test
    void testHalfOpenFailureReopensBreaker() throws InterruptedException {
        CircuitBreakerProperties fastProps = new CircuitBreakerProperties();
        fastProps.setFailureThreshold(1);
        fastProps.setRecoveryTimeoutMs(50L);
        fastProps.setHalfOpenMaxCalls(1);
        GatewayCircuitBreaker fastBreaker = new GatewayCircuitBreaker("STRIPE", "CARD", fastProps);

        fastBreaker.recordFailure();
        Thread.sleep(100);
        fastBreaker.allowRequest(); // Transition to HALF_OPEN

        fastBreaker.recordFailure();
        assertEquals(CircuitBreakerState.OPEN, fastBreaker.getState(),
                "Failure in HALF_OPEN should reopen the breaker");
    }

    @Test
    void testConsecutiveFailuresResetAfterSuccess() {
        circuitBreaker.recordFailure();
        circuitBreaker.recordSuccess(); // Resets counter
        circuitBreaker.recordFailure();

        // After reset + 1 failure, should still be CLOSED (threshold=2)
        assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
        assertEquals(1, circuitBreaker.getConsecutiveFailures());
    }

    @Test
    void testMultipleCyclesDoNotCorruptState() {
        // Open the breaker
        circuitBreaker.recordFailure();
        circuitBreaker.recordFailure();
        assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState());

        // Further failures should not change state (already OPEN)
        circuitBreaker.recordFailure();
        assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState());
    }
}
