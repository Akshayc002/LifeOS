package com.lifeos.shared.web;

import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lightweight unauthenticated ping endpoint for baseline smoke checks.
 */
@RestController
@RequestMapping("/api/v1/system")
public class SystemStatusController {

    private final String defaultCurrency;
    private final String defaultTimezone;

    public SystemStatusController(
            @Value("${lifeos.defaults.currency}") String defaultCurrency,
            @Value("${lifeos.defaults.timezone}") String defaultTimezone) {
        this.defaultCurrency = defaultCurrency;
        this.defaultTimezone = defaultTimezone;
    }

    @GetMapping("/ping")
    public Map<String, Object> ping() {
        return Map.of(
                "service", "lifeos-backend",
                "status", "UP",
                "defaultCurrency", defaultCurrency,
                "defaultTimezone", defaultTimezone,
                "timestamp", Instant.now().toString()
        );
    }
}
