package com.hotel.distribution.webhook;

import com.hotel.distribution.booking.BookingDTO;
import com.hotel.distribution.partner.Partner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final RestTemplate restTemplate;

    public WebhookService(@Qualifier("webhookRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // Fire-and-forget: runs in a separate thread, never blocks the booking transaction
    @Async
    public void notifyBookingChange(Partner buyer, BookingDTO.Response booking) {
        String url = buyer.getWebhookUrl();
        if (url == null || url.isBlank()) return;

        try {
            restTemplate.postForEntity(url, booking, Void.class);
            log.debug("Webhook delivered to {} for booking {}", url, booking.reference());
        } catch (Exception e) {
            log.warn("Webhook delivery failed to {} for booking {}: {}", url, booking.reference(), e.getMessage());
        }
    }
}
