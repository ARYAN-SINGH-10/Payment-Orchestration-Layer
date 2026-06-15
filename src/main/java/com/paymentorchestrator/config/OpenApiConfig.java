package com.paymentorchestrator.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paymentOrchestratorOpenAPI() {
        return new OpenAPI()
                .info(new Info().title("Payment Orchestration Layer API")
                        .description("API Documentation for the robust Payment Orchestration Layer. Includes endpoints for routing transactions, managing webhooks, reconciliation, and administrative monitoring.")
                        .version("v1.0.0")
                        .contact(new Contact()
                                .name("Development Team")
                                .url("https://github.com/your-repo/payment-orchestrator"))
                        .license(new License().name("Apache 2.0").url("http://springdoc.org")));
    }
}
