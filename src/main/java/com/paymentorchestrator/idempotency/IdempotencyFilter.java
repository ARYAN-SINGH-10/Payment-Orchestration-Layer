package com.paymentorchestrator.idempotency;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class IdempotencyFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (shouldCacheBody(request)) {
            CachedBodyHttpServletRequest cachedRequest = new CachedBodyHttpServletRequest(request);
            cachedRequest.setAttribute(IdempotencyConstants.CACHED_BODY_REQUEST_ATTR, cachedRequest);
            filterChain.doFilter(cachedRequest, response);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean shouldCacheBody(HttpServletRequest request) {
        return HttpMethod.POST.matches(request.getMethod())
                && "/api/v1/payments".equals(request.getRequestURI());
    }
}
