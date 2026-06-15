package com.paymentorchestrator.webhook;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(RetryScheduler.class);

    private final WebhookService webhookService;

    public RetryScheduler(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @Scheduled(fixedDelay = 2000)
    public void processRetries() {
        try {
            webhookService.processPendingRetries();
        } catch (Exception ex) {
            log.error("Error occurred while executing background webhook retries", ex);
        }
    }
}
