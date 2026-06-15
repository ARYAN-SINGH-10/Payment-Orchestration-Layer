package com.paymentorchestrator.config;

import com.paymentorchestrator.routing.RoutingStrategyType;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "routing")
public class RoutingProperties {

    private RoutingStrategyType defaultStrategy = RoutingStrategyType.HEALTH_BASED;

    public RoutingStrategyType getDefaultStrategy() {
        return defaultStrategy;
    }

    public void setDefaultStrategy(RoutingStrategyType defaultStrategy) {
        this.defaultStrategy = defaultStrategy;
    }
}
