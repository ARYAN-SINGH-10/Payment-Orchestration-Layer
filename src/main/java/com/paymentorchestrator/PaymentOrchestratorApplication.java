package com.paymentorchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.paymentorchestrator.config.CircuitBreakerProperties;
import com.paymentorchestrator.config.GatewayProperties;
import com.paymentorchestrator.config.IdempotencyProperties;
import com.paymentorchestrator.config.RoutingProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({
        RoutingProperties.class,
        GatewayProperties.class,
        CircuitBreakerProperties.class,
        IdempotencyProperties.class
})
public class PaymentOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentOrchestratorApplication.class, args);
    }
}
