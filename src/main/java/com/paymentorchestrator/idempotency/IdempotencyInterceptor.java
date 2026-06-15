package com.paymentorchestrator.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentorchestrator.entity.IdempotencyKey;
import com.paymentorchestrator.exception.IdempotencyConflictException;
import com.paymentorchestrator.exception.MissingIdempotencyKeyException;
import com.paymentorchestrator.util.RequestHashUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

@Component
public class IdempotencyInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyInterceptor.class);

    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public IdempotencyInterceptor(IdempotencyService idempotencyService, ObjectMapper objectMapper) {
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!isProtectedRequest(request)) {
            return true;
        }

        String idempotencyKey = request.getHeader(IdempotencyConstants.HEADER_NAME);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new MissingIdempotencyKeyException("Idempotency-Key header is required");
        }

        CachedBodyHttpServletRequest cachedRequest = getCachedRequest(request);
        String requestHash = RequestHashUtil.hash(cachedRequest.getCachedBody());

        IdempotencyAction action = idempotencyService.begin(
                idempotencyKey.trim(),
                IdempotencyConstants.CREATE_PAYMENT_RESOURCE,
                request.getRequestURI(),
                requestHash);

        return switch (action.getType()) {
            case PROCEED -> {
                IdempotencyContext.set(idempotencyKey.trim());
                log.info("Proceeding with idempotent request key={} path={}", idempotencyKey, request.getRequestURI());
                yield true;
            }
            case RETURN_CACHED -> {
                writeCachedResponse(response, action.getExistingRecord());
                log.info("Returning cached idempotent response for key={} status={}",
                        idempotencyKey, action.getExistingRecord().getStatus());
                yield false;
            }
            case CONFLICT -> throw new IdempotencyConflictException(
                    "A request with the same Idempotency-Key is already being processed");
        };
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception ex) {
        String idempotencyKey = IdempotencyContext.get();
        if (idempotencyKey == null) {
            return;
        }

        try {
            if (idempotencyService.isProcessing(idempotencyKey)) {
                int statusCode = response.getStatus();
                if (ex != null && statusCode < HttpServletResponse.SC_BAD_REQUEST) {
                    statusCode = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
                } else if (statusCode <= 0) {
                    statusCode = HttpServletResponse.SC_OK;
                }

                if (ex != null || statusCode >= HttpServletResponse.SC_BAD_REQUEST) {
                    String reason = ex != null
                            ? ex.getMessage()
                            : "Request failed with HTTP status " + statusCode;
                    idempotencyService.fail(idempotencyKey, statusCode, reason);
                }
            }
        } finally {
            IdempotencyContext.clear();
        }
    }

    private void writeCachedResponse(HttpServletResponse response, IdempotencyKey record) throws Exception {
        int statusCode = record.getHttpStatusCode() != null
                ? record.getHttpStatusCode()
                : HttpServletResponse.SC_OK;

        response.setStatus(statusCode);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Idempotency-Replayed", "true");

        if (record.getResponsePayload() != null) {
            response.getWriter().write(record.getResponsePayload());
        }
    }

    private CachedBodyHttpServletRequest getCachedRequest(HttpServletRequest request) {
        Object attribute = request.getAttribute(IdempotencyConstants.CACHED_BODY_REQUEST_ATTR);
        if (attribute instanceof CachedBodyHttpServletRequest cachedRequest) {
            return cachedRequest;
        }
        throw new IllegalStateException("Cached request body is not available for idempotency processing");
    }

    private boolean isProtectedRequest(HttpServletRequest request) {
        return HttpMethod.POST.matches(request.getMethod())
                && "/api/v1/payments".equals(request.getRequestURI());
    }
}
