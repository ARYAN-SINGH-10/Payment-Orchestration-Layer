package com.paymentorchestrator.routing;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

@Component
public class AtomicRoundRobinIndexProvider implements RoundRobinIndexProvider {

    private final AtomicInteger counter = new AtomicInteger(0);

    @Override
    public int nextIndex(int poolSize) {
        if (poolSize <= 0) {
            throw new IllegalArgumentException("poolSize must be greater than 0");
        }
        return Math.floorMod(counter.getAndIncrement(), poolSize);
    }
}
