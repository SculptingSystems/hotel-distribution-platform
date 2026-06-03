package com.hotel.distribution.webhook;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.distribution.partner.Partner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;

@Service
public class WebhookOutboxService {

    private static final Logger log = LoggerFactory.getLogger(WebhookOutboxService.class);
    private static final int MAX_RETRIES = 10;

    private final WebhookOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    public WebhookOutboxService(WebhookOutboxRepository outboxRepository,
                                ObjectMapper objectMapper,
                                @Qualifier("webhookRestTemplate") RestTemplate restTemplate) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.restTemplate = restTemplate;
    }

    // Called within the booking transaction — if the booking rolls back, so does this entry
    @Transactional
    public void enqueue(Partner buyer, String eventType, Object payload) {
        WebhookOutbox entry = new WebhookOutbox();
        entry.setBuyer(buyer);
        entry.setEventType(eventType);
        entry.setNextRetryAt(Instant.now());
        try {
            entry.setPayload(objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize webhook payload for event " + eventType, e);
        }
        outboxRepository.save(entry);
    }

    // Called by the scheduler — processes all pending entries
    @Transactional
    public void deliverPending() {
        outboxRepository.findPendingForDelivery(Instant.now()).forEach(entry -> {
            String url = entry.getBuyer().getWebhookUrl();

            if (url == null || url.isBlank()) {
                entry.setDeliveredAt(Instant.now()); // no URL registered, stop retrying
                outboxRepository.save(entry);
                return;
            }

            try {
                restTemplate.postForEntity(url, entry.getPayload(), Void.class);
                entry.setDeliveredAt(Instant.now());
                log.info("Webhook delivered: event={} url={}", entry.getEventType(), url);
            } catch (Exception e) {
                int attempts = entry.getRetryCount() + 1;
                entry.setRetryCount(attempts);
                // Exponential backoff: 1m, 2m, 4m, 8m ... capped at ~17h after 10 attempts
                long backoffSeconds = (long) Math.pow(2, attempts) * 60;
                entry.setNextRetryAt(Instant.now().plusSeconds(backoffSeconds));
                log.warn("Webhook delivery failed (attempt {}/{}): event={} url={} error={}",
                        attempts, MAX_RETRIES, entry.getEventType(), url, e.getMessage());
            }
            outboxRepository.save(entry);
        });
    }
}
