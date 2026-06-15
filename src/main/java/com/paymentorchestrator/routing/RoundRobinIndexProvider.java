package com.paymentorchestrator.routing;

public interface RoundRobinIndexProvider {

    int nextIndex(int poolSize);
}
