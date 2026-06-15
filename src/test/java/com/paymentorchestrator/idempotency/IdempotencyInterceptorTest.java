package com.paymentorchestrator.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentorchestrator.entity.IdempotencyKey;
import com.paymentorchestrator.entity.IdempotencyStatus;
import com.paymentorchestrator.exception.IdempotencyConflictException;
import com.paymentorchestrator.exception.MissingIdempotencyKeyException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyInterceptorTest {

    @Mock
    private IdempotencyService idempotencyService;

    private IdempotencyInterceptor interceptor;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        interceptor = new IdempotencyInterceptor(idempotencyService, objectMapper);
    }

    @AfterEach
    void tearDown() {
        IdempotencyContext.clear();
    }

    @Test
    void preHandleProceedsWhenKeyIsReserved() throws Exception {
        HttpServletRequest request = createCachedPaymentRequest("{\"merchantOrderId\":\"order-1\"}", "key-1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(idempotencyService.begin(
                eq("key-1"),
                eq(IdempotencyConstants.CREATE_PAYMENT_RESOURCE),
                eq("/api/v1/payments"),
                anyString()))
                .thenReturn(IdempotencyAction.proceed());

        boolean proceed = interceptor.preHandle(request, response, new Object());

        assertTrue(proceed);
        assertEquals("key-1", IdempotencyContext.get());
    }

    @Test
    void preHandleReturnsCachedResponseWithoutProceeding() throws Exception {
        HttpServletRequest request = createCachedPaymentRequest("{\"merchantOrderId\":\"order-1\"}", "key-1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        IdempotencyKey cached = IdempotencyKey.builder()
                .idempotencyKey("key-1")
                .status(IdempotencyStatus.COMPLETED)
                .httpStatusCode(201)
                .responsePayload("{\"id\":99}")
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(idempotencyService.begin(
                eq("key-1"),
                eq(IdempotencyConstants.CREATE_PAYMENT_RESOURCE),
                eq("/api/v1/payments"),
                anyString()))
                .thenReturn(IdempotencyAction.returnCached(cached));

        boolean proceed = interceptor.preHandle(request, response, new Object());

        assertFalse(proceed);
        assertEquals(201, response.getStatus());
        assertEquals("{\"id\":99}", response.getContentAsString());
        assertEquals("true", response.getHeader("Idempotency-Replayed"));
    }

    @Test
    void preHandleThrowsConflictForConcurrentRequest() {
        HttpServletRequest request = createCachedPaymentRequest("{\"merchantOrderId\":\"order-1\"}", "key-1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        IdempotencyKey processing = IdempotencyKey.builder()
                .idempotencyKey("key-1")
                .status(IdempotencyStatus.PROCESSING)
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(idempotencyService.begin(
                eq("key-1"),
                eq(IdempotencyConstants.CREATE_PAYMENT_RESOURCE),
                eq("/api/v1/payments"),
                anyString()))
                .thenReturn(IdempotencyAction.conflict(processing));

        assertThrows(IdempotencyConflictException.class,
                () -> interceptor.preHandle(request, response, new Object()));
    }

    @Test
    void preHandleRequiresIdempotencyHeader() {
        HttpServletRequest request = createCachedPaymentRequest("{\"merchantOrderId\":\"order-1\"}", null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThrows(MissingIdempotencyKeyException.class,
                () -> interceptor.preHandle(request, response, new Object()));
    }

    @Test
    void afterCompletionMarksFailureWhenExceptionOccurs() {
        IdempotencyContext.set("key-1");
        when(idempotencyService.isProcessing("key-1")).thenReturn(true);

        interceptor.afterCompletion(
                new MockHttpServletRequest(),
                new MockHttpServletResponse(),
                new Object(),
                new RuntimeException("boom"));

        verify(idempotencyService).fail(eq("key-1"), eq(500), eq("boom"));
    }

    private HttpServletRequest createCachedPaymentRequest(String body, String idempotencyKey) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/payments");
        request.setContent(body.getBytes());
        if (idempotencyKey != null) {
            request.addHeader(IdempotencyConstants.HEADER_NAME, idempotencyKey);
        }
        try {
            CachedBodyHttpServletRequest cachedRequest = new CachedBodyHttpServletRequest(request);
            cachedRequest.setAttribute(IdempotencyConstants.CACHED_BODY_REQUEST_ATTR, cachedRequest);
            return cachedRequest;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
